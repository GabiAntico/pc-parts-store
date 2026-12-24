package io.github.gabiantico.pcpartsstore.cart.application;

import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;

public final class DuplicateCartLineException extends InvalidRequestException {

    public static final String CODE = "cart.duplicate_product";

    DuplicateCartLineException(String slug) {
        super(CODE, "The product '" + slug + "' is in more than one line: send one line per product.");
    }
}
