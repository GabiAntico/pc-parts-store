package io.github.gabiantico.pcpartsstore.cart.domain;

import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.Optional;

/** A cart line priced with the catalog's current price; only an available line has a total. */
public record QuotedLine(String productSlug, Optional<Product> product, int quantity, LineStatus status) {

    public Optional<Money> total() {
        return status == LineStatus.AVAILABLE
                ? product.map(found -> found.price().times(quantity))
                : Optional.empty();
    }
}
