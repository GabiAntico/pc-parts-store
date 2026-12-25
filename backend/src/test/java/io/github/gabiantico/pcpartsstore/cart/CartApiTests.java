package io.github.gabiantico.pcpartsstore.cart;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** Quotes against the catalog Flyway seeds. */
@IntegrationTest
class CartApiTests {

    @Autowired
    private Api api;

    private Api.Response quote(String lines) {
        return api.post("/api/v1/cart/quote", "{\"lines\": [" + lines + "]}");
    }

    @Test
    void prices_a_cart_with_the_catalog_prices() {
        var response = quote("""
                {"product": "amd-ryzen-7-9800x3d", "quantity": 2},
                {"product": "kingston-nv3-1tb", "quantity": 1}
                """);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<List<String>>json("$.lines[*].status")).containsExactly("available", "available");
        assertThat(response.<String>json("$.lines[0].product.name")).isEqualTo("Ryzen 7 9800X3D");
        assertThat(response.<Integer>json("$.lines[0].product.price.amount")).isEqualTo(89_999_900);
        assertThat(response.<Integer>json("$.lines[0].product.stock")).isEqualTo(7);
        assertThat(response.<Integer>json("$.lines[0].total.amount")).isEqualTo(179_999_800);
        assertThat(response.<Integer>json("$.total.amount")).isEqualTo(179_999_800 + 8_999_900);
        assertThat(response.<String>json("$.total.currency")).isEqualTo("ARS");
        assertThat(response.<Integer>json("$.itemCount")).isEqualTo(3);
        assertThat(response.<Boolean>json("$.ready")).isTrue();
    }

    @Test
    void says_which_lines_cannot_be_bought_as_they_are() {
        var response = quote("""
                {"product": "crucial-pro-64gb-ddr5-5600", "quantity": 3},
                {"product": "sapphire-pulse-radeon-rx-9070-xt-16gb", "quantity": 1},
                {"product": "toaster-3000", "quantity": 1},
                {"product": "deepcool-ak400", "quantity": 1}
                """);

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<List<String>>json("$.lines[*].status"))
                .containsExactly("not_enough_stock", "out_of_stock", "not_found", "available");
        assertThat(response.<Integer>json("$.lines[0].product.stock")).isEqualTo(2);
        assertThat(response.<Object>json("$.lines[0].total")).isNull();
        assertThat(response.<Object>json("$.lines[2].product")).isNull();
        assertThat(response.<String>json("$.lines[2].slug")).isEqualTo("toaster-3000");
        assertThat(response.<Integer>json("$.total.amount")).isEqualTo(3_999_900);
        assertThat(response.<Boolean>json("$.ready")).isFalse();
    }

    @Test
    void two_lines_for_one_product_are_a_problem_with_a_code() {
        var response = quote("""
                {"product": "deepcool-ak400", "quantity": 1},
                {"product": "deepcool-ak400", "quantity": 2}
                """);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.contentType()).startsWith("application/problem+json");
        assertThat(response.<String>json("$.code")).isEqualTo("cart.duplicate_product");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"lines\": []}",
                "{\"lines\": [{\"product\": \"deepcool-ak400\", \"quantity\": 0}]}",
                "{\"lines\": [{\"product\": \"deepcool-ak400\", \"quantity\": 11}]}",
                "{\"lines\": [{\"product\": \"\", \"quantity\": 1}]}",
                "{\"lines\": [null]}",
                "{}",
                "not json"
            })
    void a_malformed_cart_is_a_400_problem(String body) {
        var response = api.post("/api/v1/cart/quote", body);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.contentType()).startsWith("application/problem+json");
    }

    @Test
    void a_cart_of_more_than_50_lines_is_refused() {
        var lines = new StringBuilder();
        for (var i = 0; i < 51; i++) {
            lines.append(i == 0 ? "" : ",")
                    .append("{\"product\": \"p")
                    .append(i)
                    .append("\", \"quantity\": 1}");
        }

        assertThat(quote(lines.toString()).status()).isEqualTo(400);
    }

    /** The page does not ask again when the language changes: a product's name is its maker's (D-029). */
    @Test
    void a_quote_is_the_same_in_every_language() {
        var cart = """
                {"lines": [{"product": "kingston-fury-beast-32gb-ddr5-6000", "quantity": 1},
                           {"product": "corsair-rm850e", "quantity": 1}]}""";

        var english = api.post("/api/v1/cart/quote", cart, Map.of("Accept-Language", "en"));
        var spanish = api.post("/api/v1/cart/quote", cart, Map.of("Accept-Language", "es"));

        assertThat(english.status()).isEqualTo(200);
        assertThat(spanish.body()).isEqualTo(english.body());
    }
}
