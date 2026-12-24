package io.github.gabiantico.pcpartsstore.payment.application;

/** The payment orchestrator, as the store's use cases see it. */
public interface PaymentGateway {

    /** Whether the store has its API key: without it, no payment can be asked for. */
    boolean isConfigured();

    /** Asks for a payment's authorization. Never throws for the orchestrator's failures: it says so instead. */
    AuthorizationResult authorize(AuthorizationRequest request);
}
