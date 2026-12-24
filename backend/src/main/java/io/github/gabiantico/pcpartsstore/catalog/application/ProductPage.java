package io.github.gabiantico.pcpartsstore.catalog.application;

import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import java.util.List;

/** One page of products; {@code page} counts from 0. */
public record ProductPage(List<Product> items, int page, int size, long totalItems) {

    public ProductPage {
        items = List.copyOf(items);
    }

    public int totalPages() {
        return (int) ((totalItems + size - 1) / size);
    }
}
