package io.github.gabiantico.pcpartsstore.catalog.application;

import io.github.gabiantico.pcpartsstore.shared.application.NotFoundException;

public final class CategoryNotFoundException extends NotFoundException {

    public static final String CODE = "catalog.category_not_found";

    CategoryNotFoundException(String slug) {
        super(CODE, "There is no category '" + slug + "'.");
    }
}
