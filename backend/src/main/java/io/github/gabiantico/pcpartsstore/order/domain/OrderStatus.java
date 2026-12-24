package io.github.gabiantico.pcpartsstore.order.domain;

import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Where an order is (docs/PRODUCT.md, "Order lifecycle"). An order only moves forward. */
public enum OrderStatus {
    /** The order exists; the orchestrator has not answered its payment yet. */
    AWAITING_PAYMENT,
    /** The payment is Unknown: the store waits for the orchestrator, and never creates another payment. */
    PAYMENT_PENDING,
    /** The money is held. */
    PAID,
    /** No money was held; the stock is back. */
    PAYMENT_FAILED,
    SHIPPED,
    CANCELLED,
    PARTIALLY_REFUNDED,
    REFUNDED;

    private static final Map<OrderStatus, Set<OrderStatus>> NEXT = Map.of(
            AWAITING_PAYMENT, EnumSet.of(PAYMENT_PENDING, PAID, PAYMENT_FAILED),
            PAYMENT_PENDING, EnumSet.of(PAID, PAYMENT_FAILED),
            PAID, EnumSet.of(SHIPPED, CANCELLED),
            SHIPPED, EnumSet.of(PARTIALLY_REFUNDED, REFUNDED),
            PARTIALLY_REFUNDED, EnumSet.of(REFUNDED));

    /** Whether an order can move from this status to {@code next}: never back, never sideways. */
    public boolean canMoveTo(OrderStatus next) {
        return NEXT.getOrDefault(this, Set.of()).contains(next);
    }

    /** Whether an order can get from this status to {@code target}, in one step or more. */
    public boolean canReach(OrderStatus target) {
        var seen = EnumSet.noneOf(OrderStatus.class);
        var next = new ArrayDeque<>(NEXT.getOrDefault(this, Set.of()));
        while (!next.isEmpty()) {
            var status = next.pop();
            if (status == target) {
                return true;
            }
            if (seen.add(status)) {
                next.addAll(NEXT.getOrDefault(status, Set.of()));
            }
        }
        return false;
    }

    /** The order's status for its payment's status; empty for a payment still being created. */
    public static Optional<OrderStatus> forPayment(PaymentStatus payment) {
        return Optional.ofNullable(
                switch (payment) {
                    case PENDING -> null;
                    case AUTHORIZED -> PAID;
                    case DECLINED, FAILED -> PAYMENT_FAILED;
                    case UNKNOWN -> PAYMENT_PENDING;
                    case CAPTURED -> SHIPPED;
                    case VOIDED, EXPIRED -> CANCELLED;
                    case PARTIALLY_REFUNDED -> PARTIALLY_REFUNDED;
                    case REFUNDED -> REFUNDED;
                });
    }
}
