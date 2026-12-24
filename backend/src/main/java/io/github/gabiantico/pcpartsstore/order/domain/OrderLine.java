package io.github.gabiantico.pcpartsstore.order.domain;

import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.UUID;

/**
 * A product of an order, as it was sold: its name and price are copied, so a later change to the catalog does not
 * change what the customer bought.
 */
public record OrderLine(
        UUID productId, String productSlug, String productName, String productBrand, Money unitPrice, int quantity) {

    public OrderLine {
        if (quantity < 1) {
            throw new IllegalArgumentException("A line has at least one unit: " + quantity);
        }
    }

    public Money total() {
        return unitPrice.times(quantity);
    }
}
