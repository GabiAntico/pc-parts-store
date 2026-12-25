package io.github.gabiantico.pcpartsstore.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.shared.application.NotFoundException;
import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogServiceTests {

    private static final Category PROCESSORS =
            new Category("processors", new LocalizedText("Processors", "Procesadores"));
    private static final Product RYZEN = new Product(
            UUID.randomUUID(),
            "ryzen",
            PROCESSORS,
            "Ryzen",
            "AMD",
            new LocalizedText("A processor.", "Un procesador."),
            List.of(),
            new Money(100, "ARS"),
            3);

    private final FakeCatalog repository = new FakeCatalog();
    private final CatalogService catalog = new CatalogService(repository);

    @Test
    void lists_every_category_when_none_is_given() {
        catalog.products(null, ProductSort.BRAND, 0, 12);

        assertThat(repository.lastCategory).isEmpty();
    }

    @Test
    void lists_one_category() {
        catalog.products("processors", ProductSort.PRICE_ASCENDING, 1, 5);

        assertThat(repository.lastCategory).contains(PROCESSORS);
    }

    @Test
    void an_unknown_category_is_not_found() {
        assertThatThrownBy(() -> catalog.products("toasters", ProductSort.BRAND, 0, 12))
                .isInstanceOf(CategoryNotFoundException.class)
                .extracting(exception -> ((NotFoundException) exception).code())
                .isEqualTo("catalog.category_not_found");
    }

    @Test
    void pages_are_between_1_and_48_products() {
        assertThatIllegalArgumentException().isThrownBy(() -> catalog.products(null, ProductSort.BRAND, 0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> catalog.products(null, ProductSort.BRAND, 0, 49));
        assertThatIllegalArgumentException().isThrownBy(() -> catalog.products(null, ProductSort.BRAND, -1, 12));
    }

    @Test
    void finds_a_product_or_says_it_is_not_found() {
        assertThat(catalog.product("ryzen")).isEqualTo(RYZEN);
        assertThatThrownBy(() -> catalog.product("toaster"))
                .isInstanceOf(ProductNotFoundException.class)
                .extracting(exception -> ((NotFoundException) exception).code())
                .isEqualTo("catalog.product_not_found");
    }

    @Test
    void counts_pages_by_rounding_up() {
        assertThat(new ProductPage(List.of(), 0, 12, 32).totalPages()).isEqualTo(3);
        assertThat(new ProductPage(List.of(), 0, 8, 32).totalPages()).isEqualTo(4);
        assertThat(new ProductPage(List.of(), 0, 12, 0).totalPages()).isZero();
    }

    @Test
    void finds_products_by_slug_and_leaves_out_the_unknown_ones() {
        assertThat(catalog.productsBySlug(List.of(RYZEN.slug(), "toaster")))
                .containsOnlyKeys(RYZEN.slug())
                .containsEntry(RYZEN.slug(), RYZEN);
    }

    private static final class FakeCatalog implements CatalogRepository {

        private Optional<Category> lastCategory;

        @Override
        public List<Category> categories() {
            return List.of(PROCESSORS);
        }

        @Override
        public Optional<Category> category(String slug) {
            return Optional.of(PROCESSORS).filter(category -> category.slug().equals(slug));
        }

        @Override
        public ProductPage products(Optional<Category> category, ProductSort sort, int page, int size) {
            lastCategory = category;
            return new ProductPage(new ArrayList<>(List.of(RYZEN)), page, size, 1);
        }

        @Override
        public Optional<Product> product(String slug) {
            return Optional.of(RYZEN).filter(product -> product.slug().equals(slug));
        }

        @Override
        public List<Product> products(Collection<String> slugs) {
            return slugs.contains(RYZEN.slug()) ? List.of(RYZEN) : List.of();
        }

        @Override
        public boolean takeStock(UUID productId, int quantity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void returnStock(UUID productId, int quantity) {
            throw new UnsupportedOperationException();
        }
    }
}
