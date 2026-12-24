package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.ConflictException;

public final class CartNotReadyException extends ConflictException {

    public static final String CODE = "checkout.cart_not_ready";

    CartNotReadyException() {
        super(
                CODE,
                "The cart changed: a product is out of stock, has fewer units left, or is no longer sold. Price the cart again.");
    }
}
