package io.github.gabiantico.pcpartsstore.payment.application;

import java.util.UUID;

/** The payment orchestrator, as the store's use cases see it. */
public interface PaymentGateway {

    /** Whether the store has its API key: without it, no payment can be asked for. */
    boolean isConfigured();

    /** Asks for a payment's authorization. Never throws for the orchestrator's failures: it says so instead. */
    AuthorizationResult authorize(AuthorizationRequest request);

    /**
     * The payment as the orchestrator has it now: {@link AuthorizationResult.Answered}, or
     * {@link AuthorizationResult.Unanswered} when it cannot say. Never throws for the orchestrator's failures.
     */
    AuthorizationResult payment(UUID paymentId);
}
