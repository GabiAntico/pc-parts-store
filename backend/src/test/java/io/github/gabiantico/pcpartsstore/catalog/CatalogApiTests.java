package io.github.gabiantico.pcpartsstore.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** The catalog API on the catalog Flyway seeds: 8 categories and 32 products. */
@IntegrationTest
class CatalogApiTests {

    private static final int SEEDED_PRODUCTS = 32;

    @Autowired
    private Api api;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void lists_the_categories_in_the_store_order() {
        var response = api.get("/api/v1/categories");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<List<String>>json("$[*].slug"))
                .containsExactly(
                        "processors",
                        "graphics-cards",
                        "motherboards",
                        "memory",
                        "storage",
                        "power-supplies",
                        "cases",
                        "cooling");
        assertThat(response.<String>json("$[1].name")).isEqualTo("Graphics cards");
    }

    @Test
    void the_first_page_has_12_products_by_brand_and_name() {
        var response = api.get("/api/v1/products");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<Integer>json("$.page")).isZero();
        assertThat(response.<Integer>json("$.size")).isEqualTo(12);
        assertThat(response.<Integer>json("$.totalItems")).isEqualTo(SEEDED_PRODUCTS);
        assertThat(response.<Integer>json("$.totalPages")).isEqualTo(3);
        List<String> brands = response.json("$.items[*].brand");
        List<String> names = response.json("$.items[*].name");
        var cards = new ArrayList<String>();
        for (var i = 0; i < brands.size(); i++) {
            cards.add((brands.get(i) + " " + names.get(i)).toLowerCase(Locale.ROOT));
        }
        assertThat(cards).hasSize(12).isSorted();
        assertThat(cards.getFirst()).startsWith("amd ");
    }

    @Test
    void a_product_card_has_its_price_in_minor_units_its_stock_and_three_highlights() {
        var response = api.get("/api/v1/products?category=processors&sort=price-desc&size=1");

        assertThat(response.<String>json("$.items[0].slug")).isEqualTo("amd-ryzen-7-9800x3d");
        assertThat(response.<String>json("$.items[0].brand")).isEqualTo("AMD");
        assertThat(response.<String>json("$.items[0].category.slug")).isEqualTo("processors");
        assertThat(response.<Integer>json("$.items[0].price.amount")).isEqualTo(89_999_900);
        assertThat(response.<String>json("$.items[0].price.currency")).isEqualTo("ARS");
        assertThat(response.<Integer>json("$.items[0].stock")).isEqualTo(7);
        assertThat(response.<List<String>>json("$.items[0].highlights[*].name"))
                .containsExactly("Cores", "Clock", "Socket");
    }

    @Test
    void lists_one_category_by_price_either_way() {
        var ascending = api.get("/api/v1/products?category=graphics-cards&sort=price-asc");
        var descending = api.get("/api/v1/products?category=graphics-cards&sort=price-desc");

        assertThat(ascending.<Integer>json("$.totalItems")).isEqualTo(4);
        assertThat(ascending.<List<String>>json("$.items[*].category.slug")).containsOnly("graphics-cards");
        List<Integer> up = ascending.json("$.items[*].price.amount");
        List<Integer> down = descending.json("$.items[*].price.amount");
        assertThat(up).isSorted();
        assertThat(down).containsExactlyElementsOf(up.reversed());
    }

    @Test
    void pages_cover_every_product_exactly_once() {
        var seen = new HashSet<String>();
        for (var page = 0; page < 5; page++) {
            List<String> slugs = api.get("/api/v1/products?sort=price-asc&size=7&page=" + page)
                    .json("$.items[*].slug");
            assertThat(slugs).allSatisfy(slug -> assertThat(seen.add(slug)).isTrue());
        }

        assertThat(seen).hasSize(SEEDED_PRODUCTS);
        assertThat(api.get("/api/v1/products?size=7&page=5").<List<?>>json("$.items"))
                .isEmpty();
    }

    @Test
    void a_page_of_products_runs_a_fixed_number_of_queries() {
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        api.get("/api/v1/products?size=48");

        // The page with its categories, the count, and the specifications in one batch: never one per product.
        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }

    @Test
    void a_product_page_has_every_specification_in_order() {
        var response = api.get("/api/v1/products/amd-ryzen-7-9800x3d");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<String>json("$.name")).isEqualTo("Ryzen 7 9800X3D");
        assertThat(response.<String>json("$.description")).contains("3D V-Cache");
        assertThat(response.<List<String>>json("$.specs[*].name"))
                .containsExactly("Cores", "Clock", "Socket", "Cache", "Power");
        assertThat(response.<String>json("$.specs[0].value")).isEqualTo("8 cores / 16 threads");
    }

    @Test
    void the_catalog_comes_in_spanish_for_whoever_asks_for_it() {
        var categories = api.get("/api/v1/categories", "es-AR,es;q=0.9,en;q=0.8");
        var product = api.get("/api/v1/products/amd-ryzen-7-9800x3d", "es");

        assertThat(categories.<List<String>>json("$[*].name"))
                .containsExactly(
                        "Procesadores",
                        "Placas de video",
                        "Motherboards",
                        "Memorias",
                        "Almacenamiento",
                        "Fuentes",
                        "Gabinetes",
                        "Refrigeración");
        assertThat(product.<String>json("$.name")).isEqualTo("Ryzen 7 9800X3D");
        assertThat(product.<String>json("$.category.name")).isEqualTo("Procesadores");
        assertThat(product.<String>json("$.description")).startsWith("Ocho núcleos Zen 5");
        assertThat(product.<List<String>>json("$.specs[*].name"))
                .containsExactly("Núcleos", "Frecuencia", "Socket", "Caché", "Consumo");
        assertThat(product.<String>json("$.specs[0].value")).isEqualTo("8 núcleos / 16 hilos");
        assertThat(api.get("/api/v1/products/corsair-rm850e", "es").<String>json("$.specs[0].name"))
                .isEqualTo("Potencia");
    }

    @Test
    void every_product_is_translated() {
        // The words the English texts are made of: one left in a Spanish text is a translation that was forgotten.
        var english = Pattern.compile(
                "\\b(cores|threads|up to|read|write|none|fixed|fully|air cooler|liquid cooler|front|rear|inch|years"
                        + "|with|for|and|the|of)\\b",
                Pattern.CASE_INSENSITIVE);
        List<String> slugs = api.get("/api/v1/products?size=48").json("$.items[*].slug");
        assertThat(slugs).hasSize(SEEDED_PRODUCTS);

        assertThat(slugs).allSatisfy(slug -> {
            var product = api.get("/api/v1/products/" + slug, "es");
            var texts = new ArrayList<String>(product.<List<String>>json("$.specs[*].value"));
            texts.add(product.json("$.description"));
            assertThat(texts).noneMatch(text -> english.matcher(text).find());
        });
    }

    @Test
    void the_first_language_the_store_speaks_is_used_and_english_when_there_is_none() {
        assertThat(api.get("/api/v1/categories", "fr-FR,es;q=0.8,en;q=0.5").<String>json("$[0].name"))
                .isEqualTo("Procesadores");
        assertThat(api.get("/api/v1/categories", "en-US,es;q=0.5").<String>json("$[0].name"))
                .isEqualTo("Processors");
        assertThat(api.get("/api/v1/categories", "fr").<String>json("$[0].name"))
                .isEqualTo("Processors");
        assertThat(api.get("/api/v1/categories").raw().headers().allValues("Vary"))
                .contains("Accept-Language");
    }

    @Test
    void an_out_of_stock_product_says_so() {
        assertThat(api.get("/api/v1/products/sapphire-pulse-radeon-rx-9070-xt-16gb")
                        .<Integer>json("$.stock"))
                .isZero();
    }

    @Test
    void an_unknown_product_is_a_problem_with_a_code() {
        var response = api.get("/api/v1/products/toaster-3000");

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.contentType()).startsWith("application/problem+json");
        assertThat(response.<String>json("$.code")).isEqualTo("catalog.product_not_found");
        assertThat(response.<String>json("$.detail")).isEqualTo("There is no product 'toaster-3000'.");
    }

    @Test
    void an_unknown_category_is_a_problem_with_a_code() {
        var response = api.get("/api/v1/products?category=toasters");

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.<String>json("$.code")).isEqualTo("catalog.category_not_found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"size=0", "size=49", "page=-1", "sort=cheapest", "page=one"})
    void a_bad_page_request_is_a_400_problem(String query) {
        var response = api.get("/api/v1/products?" + query);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.contentType()).startsWith("application/problem+json");
    }
}
