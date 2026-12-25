package io.github.gabiantico.pcpartsstore.catalog.web;

import io.github.gabiantico.pcpartsstore.catalog.application.CatalogService;
import io.github.gabiantico.pcpartsstore.catalog.application.ProductSort;
import io.github.gabiantico.pcpartsstore.catalog.web.CatalogResponses.CategoryResponse;
import io.github.gabiantico.pcpartsstore.catalog.web.CatalogResponses.ProductPageResponse;
import io.github.gabiantico.pcpartsstore.catalog.web.CatalogResponses.ProductResponse;
import io.github.gabiantico.pcpartsstore.shared.domain.Language;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catalog", description = "The store's categories and products.")
class CatalogController {

    private final CatalogService catalog;

    CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    @Operation(summary = "Every category, in the store's order")
    List<CategoryResponse> categories(Language language) {
        return catalog.categories().stream()
                .map(category -> CategoryResponse.from(category, language))
                .toList();
    }

    @GetMapping("/products")
    @Operation(
            summary = "A page of products",
            description = "All of them, or one category's. An unknown category gets 404 (catalog.category_not_found).")
    ProductPageResponse products(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "brand") @Pattern(regexp = "brand|price-asc|price-desc") String sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "12") @Min(1) @Max(CatalogService.MAX_PAGE_SIZE) int size,
            Language language) {
        return ProductPageResponse.from(catalog.products(category, sortFrom(sort), page, size), language);
    }

    @GetMapping("/products/{slug}")
    @Operation(
            summary = "One product, with all its specifications",
            description = "An unknown product gets 404 (catalog.product_not_found).")
    ProductResponse product(@PathVariable String slug, Language language) {
        return ProductResponse.from(catalog.product(slug), language);
    }

    private static ProductSort sortFrom(String parameter) {
        return switch (parameter) {
            case "price-asc" -> ProductSort.PRICE_ASCENDING;
            case "price-desc" -> ProductSort.PRICE_DESCENDING;
            default -> ProductSort.BRAND;
        };
    }
}
