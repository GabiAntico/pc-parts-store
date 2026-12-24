package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.shared.application.ConflictException;
import java.util.Locale;

/** An action of the back office that the order, or its payment, does not allow as it is now. */
public final class OrderActionException extends ConflictException {

    private OrderActionException(String code, String message) {
        super(code, message);
    }

    static OrderActionException cannotShip(Order order) {
        return new OrderActionException(
                "order.cannot_ship", "Only a paid order can be shipped: this one is " + status(order) + ".");
    }

    static OrderActionException cannotCancel(Order order) {
        return new OrderActionException(
                "order.cannot_cancel", "Only a paid order can be cancelled: this one is " + status(order) + ".");
    }

    static OrderActionException cannotRefund(Order order) {
        return new OrderActionException(
                "order.cannot_refund", "Only a shipped order can be refunded: this one is " + status(order) + ".");
    }

    /** The order looked right, but the orchestrator refuses, such as when the authorization expired. */
    static OrderActionException paymentRejected(String reason) {
        return new OrderActionException(
                "order.payment_rejected", "The payment service does not allow it (" + reason + ").");
    }

    static OrderActionException nothingToRelease() {
        return new OrderActionException(
                "order.nothing_to_release", "No payment holds money that this order does not account for.");
    }

    static OrderActionException refundTooLarge() {
        return new OrderActionException(
                "order.refund_too_large", "The refund is more than what is left of the order's payment.");
    }

    static OrderActionException refundExists() {
        return new OrderActionException(
                "order.refund_exists", "This refund was already sent with another amount. Use a new id for a new one.");
    }

    private static String status(Order order) {
        return order.status().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
