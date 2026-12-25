package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;

public final class OneCardException extends InvalidRequestException {

    public static final String CODE = "checkout.one_card";

    public OneCardException() {
        super(CODE, "Choose one card: a test card or one from Mercado Pago's form.");
    }
}
