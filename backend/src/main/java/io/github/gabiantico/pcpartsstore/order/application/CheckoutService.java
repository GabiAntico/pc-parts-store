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
import io.github.gabiantico.pcpartsstore.payment.domain.TestCard;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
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

    private final CartService carts;
    private final CatalogService catalog;
    private final PaymentGateway payments;
    private final OrderRepository orders;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final TransactionTemplate readOnly;

    public CheckoutService(
            CartService carts,
            CatalogService catalog,
            PaymentGateway payments,
            OrderRepository orders,
            Clock clock,
            PlatformTransactionManager transactions) {
        this.carts = carts;
        this.catalog = catalog;
        this.payments = payments;
        this.orders = orders;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
    }

    /**
     * Places the order, or repeats it when the browser sends its id again.
     *
     * @throws InvalidOrderIdException when the id is not a random UUID: it is what keeps the order private (D-019)
     * @throws UnknownTestCardException when the card is none of the test cards
     * @throws OrderConflictException when the id is an order placed with something else
     * @throws CartNotReadyException when a line cannot be bought as it is: nothing is taken or saved
     * @throws PaymentsUnavailableException when the store has no API key for the orchestrator
     */
    public PlacedOrder place(PlaceOrderCommand command) {
        if (!isRandom(command.orderId())) {
            throw new InvalidOrderIdException();
        }
        var card = TestCard.byId(command.testCard()).orElseThrow(UnknownTestCardException::new);
        var existing = find(command.orderId());
        if (existing.isPresent()) {
            return new PlacedOrder(repeat(existing.get(), command, card), false);
        }
        if (!payments.isConfigured()) {
            throw new PaymentsUnavailableException();
        }
        Order order;
        try {
            order = transaction.execute(status -> takeStockAndSave(command, card));
        } catch (DataIntegrityViolationException exception) {
            // Another request with this id saved its order first: this one repeats it.
            var saved = find(command.orderId()).orElseThrow(() -> exception);
            return new PlacedOrder(repeat(saved, command, card), false);
        }
        return new PlacedOrder(pay(order), true);
    }

    /** @throws OrderNotFoundException when there is no order with this id */
    public Order order(UUID id) {
        return find(id).orElseThrow(OrderNotFoundException::new);
    }

    private Order repeat(Order order, PlaceOrderCommand command, TestCard card) {
        var lines = command.lines().stream()
                .map(line -> new ProductQuantity(line.productSlug(), line.quantity()))
                .toList();
        if (!order.placedWith(lines, command.customer(), command.shippingAddress(), card.token())) {
            throw new OrderConflictException();
        }
        // Not answered yet, or unknown: asking again with the same key is safe, and finds out.
        return switch (order.status()) {
            case AWAITING_PAYMENT, PAYMENT_PENDING -> pay(order);
            default -> order;
        };
    }

    private Order takeStockAndSave(PlaceOrderCommand command, TestCard card) {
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
        if (!catalog.takeStock(units(lines))) {
            throw new CartNotReadyException();
        }
        var order = Order.place(
                command.orderId(),
                orders.nextNumber(),
                command.customer(),
                command.shippingAddress(),
                lines,
                card.token(),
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
            case Answered answered ->
                apply = current -> current.paymentAnswered(
                        answered.paymentId(), answered.status(), answered.statusReason(), clock.instant());
            // No payment was created, so failing the order and returning its stock is safe.
            case Refused refused -> apply = current -> current.paymentRefused(refused.reason(), clock.instant());
            case Unanswered unanswered -> {
                log.info("Order {} awaits its payment: {}", order.reference(), unanswered.reason());
                return order;
            }
        }
        try {
            return transaction.execute(status -> {
                var current = orders.find(order.id()).orElseThrow();
                if (apply.test(current)) {
                    if (current.status() == OrderStatus.PAYMENT_FAILED) {
                        catalog.returnStock(units(current.lines()));
                    }
                    orders.update(current);
                }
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

    private static Map<UUID, Integer> units(List<OrderLine> lines) {
        return lines.stream().collect(Collectors.toMap(OrderLine::productId, OrderLine::quantity, Integer::sum));
    }
}
