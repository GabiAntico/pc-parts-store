package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.UnavailableException;

public final class PaymentsUnavailableException extends UnavailableException {

    public static final String CODE = "checkout.payments_unavailable";

    PaymentsUnavailableException() {
        super(CODE, "Payments are not set up in this store: it has no API key for the payment orchestrator.");
    }
}
