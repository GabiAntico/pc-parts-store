package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * An order as the admin sees it.
 *
 * @param conflict the payment that may hold money the order cannot account for, if any (D-021)
 */
public record BackOfficeOrder(Order order, Optional<UUID> conflict) {

    /** What the admin can do with an order. */
    public enum Action {
        SHIP,
        CANCEL,
        REFUND,
        RELEASE
    }

    /** What can be done with it as it is now. */
    public List<Action> actions() {
        return switch (order.status()) {
            case PAID -> List.of(Action.SHIP, Action.CANCEL);
            case SHIPPED, PARTIALLY_REFUNDED -> List.of(Action.REFUND);
            case PAYMENT_FAILED, CANCELLED -> conflict.isPresent() ? List.of(Action.RELEASE) : List.of();
            case AWAITING_PAYMENT, PAYMENT_PENDING, REFUNDED -> List.of();
        };
    }

    /** Whether the order ended with nothing sold, so any money its payment holds has to go back. */
    static boolean endedUnpaid(Order order) {
        return order.status() == OrderStatus.PAYMENT_FAILED || order.status() == OrderStatus.CANCELLED;
    }
}
