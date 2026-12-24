package io.github.gabiantico.pcpartsstore.payment.domain;

import java.util.Arrays;
import java.util.Optional;

/** A payment's status in the orchestrator, which is the source of truth for it (D-011). */
public enum PaymentStatus {
    PENDING("Pending"),
    AUTHORIZED("Authorized"),
    DECLINED("Declined"),
    FAILED("Failed"),
    UNKNOWN("Unknown"),
    CAPTURED("Captured"),
    VOIDED("Voided"),
    EXPIRED("Expired"),
    PARTIALLY_REFUNDED("PartiallyRefunded"),
    REFUNDED("Refunded");

    private final String orchestratorName;

    PaymentStatus(String orchestratorName) {
        this.orchestratorName = orchestratorName;
    }

    /** Whether the payment ended with none of the customer's money held or taken. */
    public boolean holdsNoMoney() {
        return switch (this) {
            case DECLINED, FAILED, VOIDED, EXPIRED, REFUNDED -> true;
            case PENDING, UNKNOWN, AUTHORIZED, CAPTURED, PARTIALLY_REFUNDED -> false;
        };
    }

    /** The status as the orchestrator writes it, such as {@code PartiallyRefunded}; empty for one it added later. */
    public static Optional<PaymentStatus> fromOrchestrator(String name) {
        return Arrays.stream(values())
                .filter(status -> status.orchestratorName.equals(name))
                .findFirst();
    }
}
