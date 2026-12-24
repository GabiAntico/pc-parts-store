package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.NotFoundException;

public final class OrderNotFoundException extends NotFoundException {

    public static final String CODE = "order.not_found";

    OrderNotFoundException() {
        super(CODE, "There is no such order.");
    }
}
