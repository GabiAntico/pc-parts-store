package io.github.gabiantico.pcpartsstore.payment.application;

import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import java.util.UUID;

/** What the orchestrator said about a payment to authorize, or why it said nothing. */
public sealed interface AuthorizationResult {

    /**
     * The orchestrator created the payment, or returned the one it already had for the key.
     *
     * @param statusReason why it is declined, failed or unknown, such as {@code insufficient_funds}; else null
     * @param refundedAmount everything refunded from it so far, in minor units
     */
    record Answered(UUID paymentId, PaymentStatus status, String statusReason, long refundedAmount)
            implements AuthorizationResult {}

    /**
     * No answer to rely on: the orchestrator was down, slow, or still busy with the same key. The payment may or
     * may not exist; trying again with the same idempotency key is safe and finds out.
     */
    record Unanswered(String reason) implements AuthorizationResult {}

    /**
     * The orchestrator refused the request (a bad request, a broken rule), so it created no payment for it, and trying
     * again with the same request will not help.
     */
    record Refused(String reason) implements AuthorizationResult {}
}
