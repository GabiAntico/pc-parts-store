package io.github.gabiantico.pcpartsstore.catalog.application;

import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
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

    /** The products with these slugs, by slug; a slug with no product is left out. */
    public Map<String, Product> productsBySlug(Collection<String> slugs) {
        return repository.products(slugs).stream().collect(Collectors.toMap(Product::slug, product -> product));
    }

    /** @throws ProductNotFoundException when the product does not exist */
    public Product product(String slug) {
        return repository.product(slug).orElseThrow(() -> new ProductNotFoundException(slug));
    }
}
