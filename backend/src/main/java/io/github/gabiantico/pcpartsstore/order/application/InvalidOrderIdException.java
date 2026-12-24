package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;

public final class InvalidOrderIdException extends InvalidRequestException {

    public static final String CODE = "checkout.invalid_order_id";

    InvalidOrderIdException() {
        super(CODE, "An order's id is a random UUID (version 4), such as the one crypto.randomUUID() makes.");
    }
}
