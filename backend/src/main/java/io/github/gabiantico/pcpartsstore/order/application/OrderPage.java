package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import java.util.List;

/** One page of orders; {@code page} counts from 0. */
public record OrderPage(List<Order> items, int page, int size, long totalItems) {

    public OrderPage {
        items = List.copyOf(items);
    }

    public int totalPages() {
        return (int) ((totalItems + size - 1) / size);
    }
}
