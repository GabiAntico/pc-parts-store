package io.github.gabiantico.pcpartsstore.payment.application;

import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.UUID;

/** The payment orchestrator, as the store's use cases see it. */
public interface PaymentGateway {

    /** The code of a key that was already used for another request. */
    String KEY_REUSED = "idempotency.key_reused";

    /** The code of a refund for more than what is left of the payment. */
    String REFUND_TOO_LARGE = "payment.refund_exceeds_captured_amount";

    /** Whether the store has its API key: without it, no payment can be asked for. */
    boolean isConfigured();

    /** Asks for a payment's authorization. Never throws for the orchestrator's failures: it says so instead. */
    AuthorizationResult authorize(AuthorizationRequest request);

    /**
     * The payment as the orchestrator has it now: {@link AuthorizationResult.Answered}, or
     * {@link AuthorizationResult.Unanswered} when it cannot say. Never throws for the orchestrator's failures.
     */
    AuthorizationResult payment(UUID paymentId);

    /** Takes the money an authorized payment holds. Never throws for the orchestrator's failures. */
    OperationResult capture(UUID paymentId);

    /** Releases the money an authorized payment holds. Never throws for the orchestrator's failures. */
    OperationResult voidPayment(UUID paymentId);

    /**
     * Gives back part or all of a captured payment. Never throws for the orchestrator's failures.
     *
     * @param idempotencyKey the same on every try of the same refund, so it is never done twice
     */
    OperationResult refund(UUID paymentId, Money amount, String idempotencyKey);
}
