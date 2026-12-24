package io.github.gabiantico.pcpartsstore.cart.application;

import io.github.gabiantico.pcpartsstore.cart.domain.CartLine;
import io.github.gabiantico.pcpartsstore.cart.domain.CartQuote;
import io.github.gabiantico.pcpartsstore.catalog.application.CatalogService;
import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Prices a cart the browser keeps, with the catalog's current prices and stock (docs/PRODUCT.md). */
@Service
@Transactional(readOnly = true)
public class CartService {

    private final CatalogService catalog;

    public CartService(CatalogService catalog) {
        this.catalog = catalog;
    }

    /** @throws DuplicateCartLineException when two lines name the same product */
    public CartQuote quote(List<CartLine> lines) {
        var slugs = new HashSet<String>();
        for (var line : lines) {
            if (!slugs.add(line.productSlug())) {
                throw new DuplicateCartLineException(line.productSlug());
            }
        }
        return CartQuote.of(lines, catalog.productsBySlug(slugs));
    }
}
