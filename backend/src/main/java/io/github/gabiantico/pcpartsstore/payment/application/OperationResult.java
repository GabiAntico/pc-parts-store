package io.github.gabiantico.pcpartsstore.payment.application;

import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import java.util.UUID;

/** What came of capturing, voiding or refunding a payment. */
public sealed interface OperationResult {

    /**
     * It is done, now or by an earlier try with the same key.
     *
     * @param status the payment's status now
     * @param refundedAmount everything refunded from the payment so far, in minor units
     */
    record Done(UUID paymentId, PaymentStatus status, long refundedAmount) implements OperationResult {}

    /**
     * The orchestrator will not do it: a rule forbids it as the payment is now.
     *
     * @param code its error code, such as {@code payment.invalid_transition}
     */
    record Rejected(String code) implements OperationResult {}

    /** No answer to rely on: it may be done or not. Trying again is safe, and finds out. */
    record Unanswered(String reason) implements OperationResult {}
}
