package io.github.gabiantico.pcpartsstore.catalog.application;

import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Where the catalog is kept. The infrastructure layer implements it (D-013). */
public interface CatalogRepository {

    /** Every category, in the store's order. */
    List<Category> categories();

    Optional<Category> category(String slug);

    /** A page of the products in a category, or of all of them when {@code category} is empty. */
    ProductPage products(Optional<Category> category, ProductSort sort, int page, int size);

    Optional<Product> product(String slug);

    /** The products with these slugs; a slug with no product is left out. */
    List<Product> products(Collection<String> slugs);

    /**
     * Takes {@code quantity} units of a product out of its stock, only if that many are left: in one statement, so
     * two checkouts can never sell the same unit.
     *
     * @return false when fewer are left, and nothing changed
     */
    boolean takeStock(UUID productId, int quantity);

    /** Puts units back into a product's stock: those of an order that will not be paid. */
    void returnStock(UUID productId, int quantity);
}
