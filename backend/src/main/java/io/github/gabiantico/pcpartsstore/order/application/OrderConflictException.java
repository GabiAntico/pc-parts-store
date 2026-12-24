package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.ConflictException;

public final class OrderConflictException extends ConflictException {

    public static final String CODE = "checkout.order_exists";

    OrderConflictException() {
        super(CODE, "An order with this id was placed with other products, customer, address or card.");
    }
}
