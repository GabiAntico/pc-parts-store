package io.github.gabiantico.pcpartsstore.cart.domain;

/** Whether a cart line can be bought as it is. */
public enum LineStatus {
    /** Enough units in stock. */
    AVAILABLE,
    /** Some units are in stock, but fewer than the line asks for. */
    NOT_ENOUGH_STOCK,
    /** No unit is in stock. */
    OUT_OF_STOCK,
    /** The product is no longer in the catalog. */
    NOT_FOUND
}
