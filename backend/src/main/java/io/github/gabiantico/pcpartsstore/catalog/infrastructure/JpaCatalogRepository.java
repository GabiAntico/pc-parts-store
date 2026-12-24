package io.github.gabiantico.pcpartsstore.catalog.infrastructure;

import io.github.gabiantico.pcpartsstore.catalog.application.CatalogRepository;
import io.github.gabiantico.pcpartsstore.catalog.application.ProductPage;
import io.github.gabiantico.pcpartsstore.catalog.application.ProductSort;
import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class JpaCatalogRepository implements CatalogRepository {

    private final CategoryJpaRepository categories;
    private final ProductJpaRepository products;

    JpaCatalogRepository(CategoryJpaRepository categories, ProductJpaRepository products) {
        this.categories = categories;
        this.products = products;
    }

    @Override
    public List<Category> categories() {
        return categories.findAllByOrderByPositionAsc().stream()
                .map(CategoryEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<Category> category(String slug) {
        return categories.findBySlug(slug).map(CategoryEntity::toDomain);
    }

    @Override
    public ProductPage products(Optional<Category> category, ProductSort sort, int page, int size) {
        var request = PageRequest.of(page, size, order(sort));
        var found = category.map(c -> products.findByCategorySlug(c.slug(), request))
                .orElseGet(() -> products.findAll(request));
        return new ProductPage(found.map(ProductEntity::toDomain).getContent(), page, size, found.getTotalElements());
    }

    @Override
    public Optional<Product> product(String slug) {
        return products.findBySlug(slug).map(ProductEntity::toDomain);
    }

    @Override
    public List<Product> products(Collection<String> slugs) {
        if (slugs.isEmpty()) {
            return List.of();
        }
        return products.findBySlugIn(slugs).stream()
                .map(ProductEntity::toDomain)
                .toList();
    }

    @Override
    public boolean takeStock(UUID productId, int quantity) {
        return products.takeStock(productId, quantity) == 1;
    }

    @Override
    public void returnStock(UUID productId, int quantity) {
        if (products.returnStock(productId, quantity) != 1) {
            throw new IllegalStateException("No product " + productId + " to return stock to");
        }
    }

    /**
     * By brand and name, as a card reads, ignoring case ("be quiet!" among the B's). The slug breaks the last tie:
     * it is unique, so a page never repeats a product of another.
     */
    private static Sort order(ProductSort sort) {
        var byBrand = Sort.by(
                Sort.Order.asc("brand").ignoreCase(), Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("slug"));
        return switch (sort) {
            case BRAND -> byBrand;
            case PRICE_ASCENDING -> Sort.by("priceAmount").ascending().and(byBrand);
            case PRICE_DESCENDING -> Sort.by("priceAmount").descending().and(byBrand);
        };
    }
}
