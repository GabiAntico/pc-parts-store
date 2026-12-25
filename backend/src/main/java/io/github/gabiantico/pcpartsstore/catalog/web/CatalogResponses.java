package io.github.gabiantico.pcpartsstore.catalog.web;

import io.github.gabiantico.pcpartsstore.catalog.application.ProductPage;
import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.catalog.domain.ProductSpec;
import io.github.gabiantico.pcpartsstore.shared.domain.Language;
import io.github.gabiantico.pcpartsstore.shared.web.MoneyResponse;
import java.util.List;

/** The catalog's response bodies. */
final class CatalogResponses {

    /** How many specifications a product card shows. */
    static final int HIGHLIGHTS = 3;

    private CatalogResponses() {}

    record CategoryResponse(String slug, String name) {
        static CategoryResponse from(Category category, Language language) {
            return new CategoryResponse(category.slug(), category.name().in(language));
        }
    }

    record SpecResponse(String name, String value) {
        static SpecResponse from(ProductSpec spec, Language language) {
            return new SpecResponse(spec.name().in(language), spec.value().in(language));
        }
    }

    /** A product in a list: its first specifications are its highlights. */
    record ProductSummaryResponse(
            String slug,
            String name,
            String brand,
            CategoryResponse category,
            MoneyResponse price,
            int stock,
            List<SpecResponse> highlights) {
        static ProductSummaryResponse from(Product product, Language language) {
            return new ProductSummaryResponse(
                    product.slug(),
                    product.name(),
                    product.brand(),
                    CategoryResponse.from(product.category(), language),
                    MoneyResponse.from(product.price()),
                    product.stock(),
                    product.specs().stream()
                            .limit(HIGHLIGHTS)
                            .map(spec -> SpecResponse.from(spec, language))
                            .toList());
        }
    }

    record ProductResponse(
            String slug,
            String name,
            String brand,
            CategoryResponse category,
            String description,
            MoneyResponse price,
            int stock,
            List<SpecResponse> specs) {
        static ProductResponse from(Product product, Language language) {
            return new ProductResponse(
                    product.slug(),
                    product.name(),
                    product.brand(),
                    CategoryResponse.from(product.category(), language),
                    product.description().in(language),
                    MoneyResponse.from(product.price()),
                    product.stock(),
                    product.specs().stream()
                            .map(spec -> SpecResponse.from(spec, language))
                            .toList());
        }
    }

    /** {@code page} counts from 0. */
    record ProductPageResponse(
            List<ProductSummaryResponse> items, int page, int size, long totalItems, int totalPages) {
        static ProductPageResponse from(ProductPage page, Language language) {
            return new ProductPageResponse(
                    page.items().stream()
                            .map(product -> ProductSummaryResponse.from(product, language))
                            .toList(),
                    page.page(),
                    page.size(),
                    page.totalItems(),
                    page.totalPages());
        }
    }
}
