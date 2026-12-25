package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.cart.application.CartService;
import io.github.gabiantico.pcpartsstore.catalog.application.CatalogService;
import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.Order.ProductQuantity;
import io.github.gabiantico.pcpartsstore.order.domain.OrderLine;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationRequest;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Answered;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Refused;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Unanswered;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentGateway;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentOptions;
import io.github.gabiantico.pcpartsstore.payment.domain.MercadoPagoCard;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Places an order and asks the orchestrator for its payment (D-019). The stock is taken and the order saved in one
 * transaction; the orchestrator is called after it, outside any transaction, and its answer saved in another. A
 * crash in between leaves an order awaiting its payment, which a repeat of the request (same order id, same
 * idempotency key) completes without charging twice.
 */
@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    /** The orders whose payment is not settled yet: no answer, or an unknown one. */
    private static final Set<OrderStatus> WAITING = Set.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAYMENT_PENDING);

    private final CartService carts;
    private final CatalogService catalog;
    private final PaymentGateway payments;
    private final PaymentOptions options;
    private final OrderRepository orders;
    private final OrderPayments orderPayments;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final TransactionTemplate readOnly;

    CheckoutService(
            CartService carts,
            CatalogService catalog,
            PaymentGateway payments,
            PaymentOptions options,
            OrderRepository orders,
            OrderPayments orderPayments,
            Clock clock,
            PlatformTransactionManager transactions) {
        this.carts = carts;
        this.catalog = catalog;
        this.payments = payments;
        this.options = options;
        this.orders = orders;
        this.orderPayments = orderPayments;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
    }

    /**
     * Places the order, or repeats it when the browser sends its id again.
     *
     * @throws InvalidOrderIdException when the id is not a random UUID: it is what keeps the order private (D-019)
     * @throws OrderConflictException when the id is an order placed with something else
     * @throws CartNotReadyException when a line cannot be bought as it is: nothing is taken or saved
     * @throws PaymentsUnavailableException when the store has no API key for the orchestrator, or takes no cards from
     *     Mercado Pago's form and this is one
     */
    public PlacedOrder place(PlaceOrderCommand command) {
        if (!isRandom(command.orderId())) {
            throw new InvalidOrderIdException();
        }
        var existing = find(command.orderId());
        if (existing.isPresent()) {
            return new PlacedOrder(repeat(existing.get(), command), false);
        }
        if (!payments.isConfigured()) {
            throw PaymentsUnavailableException.noOrchestrator();
        }
        if (command.card() instanceof MercadoPagoCard
                && options.mercadoPagoPublicKey().isEmpty()) {
            throw PaymentsUnavailableException.noMercadoPago();
        }
        Order order;
        try {
            order = transaction.execute(status -> takeStockAndSave(command));
        } catch (DataIntegrityViolationException exception) {
            // Another request with this id saved its order first: this one repeats it.
            var saved = find(command.orderId()).orElseThrow(() -> exception);
            return new PlacedOrder(repeat(saved, command), false);
        }
        return new PlacedOrder(pay(order), true);
    }

    /**
     * Asks the orchestrator again, with the same key, about the payments of up to {@code limit} orders that have
     * been awaiting an answer, or an unknown payment, for {@code quietFor} or more: what a customer's "Try again"
     * does, without the customer (D-021).
     *
     * @return how many orders it asked about
     */
    public int askAgain(Duration quietFor, int limit) {
        if (!payments.isConfigured()) {
            return 0;
        }
        var waiting = orders.waitingSince(WAITING, clock.instant().minus(quietFor), limit);
        for (var id : waiting) {
            try {
                // First, so even an order whose question fails goes to the back of the line.
                orders.askedAbout(id, clock.instant());
                find(id).filter(order -> WAITING.contains(order.status())).ifPresent(this::pay);
            } catch (RuntimeException exception) {
                // One order's trouble never keeps the others waiting.
                log.error("Could not ask again about the payment of order {}", id, exception);
            }
        }
        return waiting.size();
    }

    /**
     * Asks again for the payment of an order that waits for it, with the card and the key it was placed with, so it
     * never charges twice. An order that does not wait is returned as it is.
     *
     * @throws OrderNotFoundException when there is no order with this id
     */
    public Order payAgain(UUID id) {
        var order = order(id);
        return WAITING.contains(order.status()) ? pay(order) : order;
    }

    /** @throws OrderNotFoundException when there is no order with this id */
    public Order order(UUID id) {
        return find(id).orElseThrow(OrderNotFoundException::new);
    }

    private Order repeat(Order order, PlaceOrderCommand command) {
        var lines = command.lines().stream()
                .map(line -> new ProductQuantity(line.productSlug(), line.quantity()))
                .toList();
        if (!order.placedWith(
                lines,
                command.customer(),
                command.shippingAddress(),
                command.card().token())) {
            throw new OrderConflictException();
        }
        // Not answered yet, or unknown: asking again with the same key is safe, and finds out.
        return WAITING.contains(order.status()) ? pay(order) : order;
    }

    private Order takeStockAndSave(PlaceOrderCommand command) {
        // Priced and checked by the backend, as the cart page shows it (D-018).
        var quote = carts.quote(command.lines());
        if (!quote.ready()) {
            throw new CartNotReadyException();
        }
        var lines = quote.lines().stream()
                .map(line -> {
                    var product = line.product().orElseThrow();
                    return new OrderLine(
                            product.id(),
                            product.slug(),
                            product.name(),
                            product.brand(),
                            product.price(),
                            line.quantity());
                })
                .toList();
        // Another checkout may have taken the last units since the quote: then this one takes none.
        if (!catalog.takeStock(OrderPayments.units(lines))) {
            throw new CartNotReadyException();
        }
        var order = Order.place(
                command.orderId(),
                orders.nextNumber(),
                command.customer(),
                command.shippingAddress(),
                lines,
                command.card().token(),
                clock.instant());
        orders.add(order);
        return order;
    }

    private Order pay(Order order) {
        if (!payments.isConfigured()) {
            return order;
        }
        var result = payments.authorize(new AuthorizationRequest(
                order.total(), order.paymentMethodToken(), order.reference(), order.idempotencyKey()));
        Predicate<Order> apply;
        switch (result) {
            case Answered answered -> {
                if (order.paymentId()
                        .filter(id -> !id.equals(answered.paymentId()))
                        .isPresent()) {
                    // The order's key now has another payment, as when the store changed merchants: a person looks.
                    log.error(
                            "The orchestrator answered for order {} with payment {}, not its {}",
                            order.reference(),
                            answered.paymentId(),
                            order.paymentId().get());
                    return order;
                }
                apply = current -> current.paymentAnswered(
                        answered.paymentId(),
                        answered.status(),
                        answered.statusReason(),
                        answered.refundedAmount(),
                        clock.instant());
            }
            // No payment was created, so failing the order and returning its stock is safe.
            case Refused refused -> apply = current -> current.paymentRefused(refused.reason(), clock.instant());
            case Unanswered unanswered -> {
                log.info("Order {} awaits its payment: {}", order.reference(), unanswered.reason());
                return order;
            }
        }
        try {
            return orderPayments.change(order.id(), current -> {
                apply.test(current);
                return current;
            });
        } catch (OptimisticLockingFailureException exception) {
            // Another request changed the order first: it is as that one left it.
            return find(order.id()).orElseThrow();
        }
    }

    private Optional<Order> find(UUID id) {
        return readOnly.execute(status -> orders.find(id));
    }

    /** A version 4 UUID, with the RFC 9562 variant: 122 random bits. */
    private static boolean isRandom(UUID id) {
        return id.version() == 4 && id.variant() == 2;
    }
}
