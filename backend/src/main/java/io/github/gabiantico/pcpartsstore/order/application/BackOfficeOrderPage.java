package io.github.gabiantico.pcpartsstore.order.application;

import java.util.List;

/** One page of orders as the admin sees them; {@code page} counts from 0. */
public record BackOfficeOrderPage(List<BackOfficeOrder> items, int page, int size, long totalItems, int totalPages) {

    public BackOfficeOrderPage {
        items = List.copyOf(items);
    }
}
