package io.github.gabiantico.pcpartsstore.catalog.domain;

import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.List;
import java.util.UUID;

/**
 * Something the store sells, with its price and the units in stock (docs/PRODUCT.md). Its name is the maker's, the
 * same in every language.
 */
public record Product(
        UUID id,
        String slug,
        Category category,
        String name,
        String brand,
        LocalizedText description,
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
