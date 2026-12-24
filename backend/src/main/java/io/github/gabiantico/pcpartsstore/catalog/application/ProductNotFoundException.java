package io.github.gabiantico.pcpartsstore.catalog.application;

import io.github.gabiantico.pcpartsstore.shared.application.NotFoundException;

public final class ProductNotFoundException extends NotFoundException {

    public static final String CODE = "catalog.product_not_found";

    ProductNotFoundException(String slug) {
        super(CODE, "There is no product '" + slug + "'.");
    }
}
