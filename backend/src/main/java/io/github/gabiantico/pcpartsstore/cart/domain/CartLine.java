package io.github.gabiantico.pcpartsstore.cart.domain;

/** A product and how many units of it the customer wants. */
public record CartLine(String productSlug, int quantity) {

    /** At most this many units of one product in a cart (docs/PRODUCT.md). */
    public static final int MAX_QUANTITY = 10;

    public CartLine {
        if (productSlug == null || productSlug.isBlank()) {
            throw new IllegalArgumentException("A line needs a product");
        }
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException("A quantity goes from 1 to " + MAX_QUANTITY + ": " + quantity);
        }
    }
}
