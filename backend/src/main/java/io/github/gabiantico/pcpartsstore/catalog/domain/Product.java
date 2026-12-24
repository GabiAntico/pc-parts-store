package io.github.gabiantico.pcpartsstore.catalog.domain;

import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.List;
import java.util.UUID;

/** Something the store sells, with its price and the units in stock (docs/PRODUCT.md). */
public record Product(
        UUID id,
        String slug,
        Category category,
        String name,
        String brand,
        String description,
        List<ProductSpec> specs,
        Money price,
        int stock) {

    public Product {
        specs = List.copyOf(specs);
        if (stock < 0) {
            throw new IllegalArgumentException("Stock cannot be negative: " + stock);
        }
    }

    public boolean inStock() {
        return stock > 0;
    }
}
