package io.github.gabiantico.pcpartsstore.catalog.application;

/** The orders a product list can come in. Ties are broken by brand and name, so pages never overlap. */
public enum ProductSort {
    /** By brand, then name. */
    BRAND,
    PRICE_ASCENDING,
    PRICE_DESCENDING
}
