package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Answered;
import io.github.gabiantico.pcpartsstore.payment.application.OperationResult;
import io.github.gabiantico.pcpartsstore.payment.application.OperationResult.Done;
import io.github.gabiantico.pcpartsstore.payment.application.OperationResult.Rejected;
import io.github.gabiantico.pcpartsstore.payment.application.OperationResult.Unanswered;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentGateway;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * What the admin does with orders (D-023): see them, ship (capture the payment), cancel (void it), refund, and
 * release the money held for an order that failed (D-024). The
 * orchestrator does each thing first, outside any transaction, and the order follows its payment, as it does with a
 * webhook. Every action can be sent again: one already done answers with the order as it is.
 */
@Service
public class BackOfficeOrders {

    public static final int MAX_PAGE_SIZE = 100;

    private static final Logger log = LoggerFactory.getLogger(BackOfficeOrders.class);

    /** The orders whose money was taken: they shipped. */
    private static final Set<OrderStatus> SHIPPED =
            Set.of(OrderStatus.SHIPPED, OrderStatus.PARTIALLY_REFUNDED, OrderStatus.REFUNDED);

    private static final Set<OrderStatus> CANCELLED = Set.of(OrderStatus.CANCELLED);

    private static final int SAVE_TRIES = 3;

    private final OrderRepository orders;
    private final OrderPayments orderPayments;
    private final ReceivedPaymentEvents received;
    private final PaymentGateway payments;
    private final Clock clock;
    private final TransactionTemplate readOnly;

    BackOfficeOrders(
            OrderRepository orders,
            OrderPayments orderPayments,
            ReceivedPaymentEvents received,
            PaymentGateway payments,
            Clock clock,
            PlatformTransactionManager transactions) {
        this.orders = orders;
        this.orderPayments = orderPayments;
        this.received = received;
        this.payments = payments;
        this.clock = clock;
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
    }

    /** The orders, newest first: all of them, or those in one status. */
    public BackOfficeOrderPage orders(Optional<OrderStatus> status, int page, int size) {
        return readOnly.execute(transaction -> withConflicts(orders.page(status, page, size)));
    }

    /** The orders with a payment in conflict, newest first: the ones a person has to look at. */
    public BackOfficeOrderPage ordersInConflict(int page, int size) {
        return readOnly.execute(transaction -> withConflicts(orders.page(received.ordersInConflict(), page, size)));
    }

    private BackOfficeOrderPage withConflicts(OrderPage found) {
        var conflicts = received.conflicts(found.items().stream().map(Order::id).toList());
        return new BackOfficeOrderPage(
                found.items().stream()
                        .map(order -> new BackOfficeOrder(order, Optional.ofNullable(conflicts.get(order.id()))))
                        .toList(),
                found.page(),
                found.size(),
                found.totalItems(),
                found.totalPages());
    }

    private BackOfficeOrder withConflict(Order order) {
        return new BackOfficeOrder(order, conflictOf(order));
    }

    private Optional<UUID> conflictOf(Order order) {
        return Optional.ofNullable(received.conflicts(List.of(order.id())).get(order.id()));
    }

    /** @throws OrderNotFoundException when there is no order with this id */
    public BackOfficeOrder order(UUID id) {
        return withConflict(find(id));
    }

    private Order find(UUID id) {
        return readOnly.execute(transaction -> orders.find(id)).orElseThrow(OrderNotFoundException::new);
    }

    /**
     * Ships a paid order: its payment is captured, which takes the money.
     *
     * @throws OrderActionException when the order is not paid, or its payment cannot be captured any more
     * @throws OrderActionUnavailableException when the orchestrator did not confirm it
     */
    public BackOfficeOrder ship(UUID id) {
        var order = find(id);
        if (SHIPPED.contains(order.status())) {
            return withConflict(order); // A repeat.
        }
        if (order.status() != OrderStatus.PAID) {
            throw OrderActionException.cannotShip(order);
        }
        var paymentId = order.paymentId().orElseThrow();
        var shipped = follow(order, ask(() -> payments.capture(paymentId)), SHIPPED);
        log.info("Order {} shipped", shipped.reference());
        return withConflict(shipped);
    }

    /**
     * Cancels a paid order that has not shipped: its payment is voided, which releases the money, and its stock
     * goes back.
     *
     * @throws OrderActionException when the order is not paid, or already shipped
     * @throws OrderActionUnavailableException when the orchestrator did not confirm it
     */
    public BackOfficeOrder cancel(UUID id) {
        var order = find(id);
        if (CANCELLED.contains(order.status())) {
            return withConflict(order); // A repeat.
        }
        if (order.status() != OrderStatus.PAID) {
            throw OrderActionException.cannotCancel(order);
        }
        var paymentId = order.paymentId().orElseThrow();
        var cancelled = follow(order, ask(() -> payments.voidPayment(paymentId)), CANCELLED);
        log.info("Order {} cancelled", cancelled.reference());
        return withConflict(cancelled);
    }

    /**
     * Gives back part or all of a shipped order's money.
     *
     * @param refundId chosen by the caller: the same id is the same refund, however many times it is sent
     * @param amount in minor units of the order's currency
     * @throws OrderActionException when the order has not shipped, the amount is more than what is left, or the id
     *     was sent with another amount
     * @throws OrderActionUnavailableException when the orchestrator did not confirm it
     */
    public BackOfficeOrder refund(UUID id, UUID refundId, long amount) {
        var order = find(id);
        // Not checked against what is left: a repeat of the last refund finds nothing left, and is still that refund.
        if (!SHIPPED.contains(order.status())) {
            throw OrderActionException.cannotRefund(order);
        }
        var paymentId = order.paymentId().orElseThrow();
        var money = new Money(amount, order.total().currency());
        var key = "refund-" + order.id() + "-" + refundId;
        var refunded = follow(order, ask(() -> payments.refund(paymentId, money, key)), SHIPPED);
        log.info("Refund {} of {} for order {}", refundId, amount, refunded.reference());
        return withConflict(refunded);
    }

    /**
     * Gives back the money a payment holds, or took, for an order that failed or was cancelled: an event said so,
     * and the order could not follow it (D-021). The order stays as it is, and its conflict is resolved.
     *
     * @throws OrderActionException when there is no such payment, or it has not settled yet
     * @throws OrderActionUnavailableException when the orchestrator did not confirm it
     */
    public BackOfficeOrder release(UUID id) {
        var order = find(id);
        var conflict = conflictOf(order);
        if (conflict.isEmpty() && received.hadConflict(id)) {
            return withConflict(order); // A repeat.
        }
        if (conflict.isEmpty() || !BackOfficeOrder.endedUnpaid(order)) {
            throw OrderActionException.nothingToRelease();
        }
        var paymentId = conflict.get();
        var status = giveBack(order, paymentId);
        if (!status.holdsNoMoney()) {
            throw OrderActionException.paymentRejected("the payment is " + status);
        }
        received.resolveConflicts(id);
        log.info("The money held by payment {} for order {} was released", paymentId, order.reference());
        return withConflict(order);
    }

    /** The payment's status once its money is given back, or as it is when there is nothing to give, or not yet. */
    private PaymentStatus giveBack(Order order, UUID paymentId) {
        var payment = current(paymentId);
        var result = switch (payment.status()) {
            case AUTHORIZED -> payments.voidPayment(paymentId);
            case CAPTURED, PARTIALLY_REFUNDED ->
                payments.refund(
                        paymentId,
                        new Money(
                                order.total().amount() - payment.refundedAmount(),
                                order.total().currency()),
                        "release-" + order.id());
            default -> new Done(paymentId, payment.status(), payment.refundedAmount());
        };
        return switch (result) {
            case Done done -> done.status();
            // The payment changed since it was read, as when the button was pressed twice.
            case Rejected rejected -> current(paymentId).status();
            case Unanswered unanswered -> throw new OrderActionUnavailableException();
        };
    }

    private Answered current(UUID paymentId) {
        if (payments.payment(paymentId) instanceof Answered answered) {
            return answered;
        }
        throw new OrderActionUnavailableException();
    }

    private OperationResult ask(Supplier<OperationResult> operation) {
        return payments.isConfigured() ? operation.get() : new Unanswered("no_api_key");
    }

    /** The order after what the orchestrator answered, when that leaves it in one of the {@code expected} statuses. */
    private Order follow(Order order, OperationResult result, Set<OrderStatus> expected) {
        return switch (result) {
            case Done done -> {
                var after = save(
                        order.id(),
                        current -> current.paymentAnswered(
                                done.paymentId(), done.status(), null, done.refundedAmount(), clock.instant()));
                if (!expected.contains(after.status())) {
                    throw OrderActionException.paymentRejected("the payment is " + done.status());
                }
                yield after;
            }
            case Rejected rejected -> rejected(order, rejected.code(), expected);
            case Unanswered unanswered -> {
                log.warn("No confirmation about the payment of {}: {}", order.reference(), unanswered.reason());
                throw new OrderActionUnavailableException();
            }
        };
    }

    /**
     * Refused, perhaps because the payment moved on without the store hearing of it: an earlier try whose answer
     * was lost, or a webhook on its way. The order follows the payment first, and then it may be done already.
     */
    private Order rejected(Order order, String code, Set<OrderStatus> expected) {
        if (code.equals(PaymentGateway.KEY_REUSED)) {
            throw OrderActionException.refundExists();
        }
        var after = refresh(order);
        if (code.equals(PaymentGateway.REFUND_TOO_LARGE)) {
            throw OrderActionException.refundTooLarge();
        }
        if (!expected.contains(order.status()) && expected.contains(after.status())) {
            return after;
        }
        throw OrderActionException.paymentRejected(code);
    }

    private Order refresh(Order order) {
        var answered = current(order.paymentId().orElseThrow());
        return save(
                order.id(),
                current -> current.paymentAnswered(
                        answered.paymentId(),
                        answered.status(),
                        answered.statusReason(),
                        answered.refundedAmount(),
                        clock.instant()));
    }

    /** The webhook of the same change often arrives at the same moment: whoever is second starts over on top of it. */
    private Order save(UUID id, Consumer<Order> change) {
        for (var attempt = 1; ; attempt++) {
            try {
                return orderPayments.change(id, current -> {
                    change.accept(current);
                    return current;
                });
            } catch (OptimisticLockingFailureException exception) {
                if (attempt == SAVE_TRIES) {
                    // The orchestrator did it; its webhook, or the next try, brings the order up to date.
                    throw new OrderActionUnavailableException();
                }
            }
        }
    }
}
