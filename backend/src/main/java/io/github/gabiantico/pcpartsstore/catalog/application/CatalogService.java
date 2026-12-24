package io.github.gabiantico.pcpartsstore.catalog.application;

import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Browsing the catalog: its categories, a page of products and one product. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    public static final int MAX_PAGE_SIZE = 48;

    private final CatalogRepository repository;

    public CatalogService(CatalogRepository repository) {
        this.repository = repository;
    }

    public List<Category> categories() {
        return repository.categories();
    }

    /**
     * A page of products, from all categories when {@code categorySlug} is null.
     *
     * @throws CategoryNotFoundException when the category does not exist
     */
    public ProductPage products(String categorySlug, ProductSort sort, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page >= 0 and 1 <= size <= " + MAX_PAGE_SIZE);
        }
        var category = Optional.ofNullable(categorySlug)
                .map(slug -> repository.category(slug).orElseThrow(() -> new CategoryNotFoundException(slug)));
        return repository.products(category, sort, page, size);
    }

    /**
     * Takes units of each product out of its stock, in the caller's transaction. Products are updated in one
     * order, by id, so two checkouts never wait for each other in a circle.
     *
     * @return false when a product has fewer units left: the caller rolls back what was taken
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean takeStock(Map<UUID, Integer> units) {
        return new TreeMap<>(units)
                .entrySet().stream().allMatch(unit -> repository.takeStock(unit.getKey(), unit.getValue()));
    }

    /** Puts units back into the stock of each product, in the caller's transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void returnStock(Map<UUID, Integer> units) {
        new TreeMap<>(units).forEach(repository::returnStock);
    }

    /** The products with these slugs, by slug; a slug with no product is left out. */
    public Map<String, Product> productsBySlug(Collection<String> slugs) {
        return repository.products(slugs).stream().collect(Collectors.toMap(Product::slug, product -> product));
    }

    /** @throws ProductNotFoundException when the product does not exist */
    public Product product(String slug) {
        return repository.product(slug).orElseThrow(() -> new ProductNotFoundException(slug));
    }
}
