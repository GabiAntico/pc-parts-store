package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.UnavailableException;

public final class PaymentsUnavailableException extends UnavailableException {

    public static final String CODE = "checkout.payments_unavailable";

    private PaymentsUnavailableException(String message) {
        super(CODE, message);
    }

    static PaymentsUnavailableException noOrchestrator() {
        return new PaymentsUnavailableException(
                "Payments are not set up in this store: it has no API key for the payment orchestrator.");
    }

    static PaymentsUnavailableException noMercadoPago() {
        return new PaymentsUnavailableException("Mercado Pago is not set up in this store: it has no public key.");
    }
}
