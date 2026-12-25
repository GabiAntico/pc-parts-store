package io.github.gabiantico.pcpartsstore.cart.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.gabiantico.pcpartsstore.catalog.domain.Category;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CartQuoteTests {

    private static final Category CPUS = new Category("processors", new LocalizedText("Processors", "Procesadores"));

    private static Product product(String slug, long price, int stock) {
        return new Product(
                UUID.randomUUID(),
                slug,
                CPUS,
                slug,
                "Brand",
                new LocalizedText("A product.", "Un producto."),
                List.of(),
                new Money(price, "ARS"),
                stock);
    }

    private static final Map<String, Product> CATALOG = Map.of(
            "cpu", product("cpu", 50_000_00, 7),
            "ram", product("ram", 12_500_50, 2),
            "gpu", product("gpu", 900_000_00, 0));

    @Test
    void prices_each_line_with_the_catalog_price() {
        var quote = CartQuote.of(List.of(new CartLine("cpu", 2), new CartLine("ram", 2)), CATALOG);

        assertThat(quote.lines()).extracting(QuotedLine::status).containsOnly(LineStatus.AVAILABLE);
        assertThat(quote.lines().get(0).total()).contains(new Money(100_000_00, "ARS"));
        assertThat(quote.total()).isEqualTo(new Money(125_001_00, "ARS"));
        assertThat(quote.itemCount()).isEqualTo(4);
        assertThat(quote.ready()).isTrue();
    }

    @Test
    void a_line_beyond_the_stock_is_not_enough_stock() {
        var quote = CartQuote.of(List.of(new CartLine("ram", 3)), CATALOG);

        assertThat(quote.lines().getFirst().status()).isEqualTo(LineStatus.NOT_ENOUGH_STOCK);
        assertThat(quote.lines().getFirst().total()).isEmpty();
        assertThat(quote.ready()).isFalse();
    }

    @Test
    void exactly_the_stock_is_available() {
        assertThat(CartQuote.of(List.of(new CartLine("ram", 2)), CATALOG).ready())
                .isTrue();
    }

    @Test
    void a_product_with_no_stock_is_out_of_stock() {
        assertThat(CartQuote.of(List.of(new CartLine("gpu", 1)), CATALOG)
                        .lines()
                        .getFirst()
                        .status())
                .isEqualTo(LineStatus.OUT_OF_STOCK);
    }

    @Test
    void a_product_no_longer_in_the_catalog_is_not_found() {
        var line = CartQuote.of(List.of(new CartLine("toaster", 1)), CATALOG)
                .lines()
                .getFirst();

        assertThat(line.status()).isEqualTo(LineStatus.NOT_FOUND);
        assertThat(line.product()).isEmpty();
        assertThat(line.total()).isEmpty();
    }

    @Test
    void the_total_counts_only_the_lines_that_can_be_bought() {
        var quote = CartQuote.of(
                List.of(new CartLine("cpu", 1), new CartLine("gpu", 1), new CartLine("toaster", 2)), CATALOG);

        assertThat(quote.total()).isEqualTo(new Money(50_000_00, "ARS"));
        assertThat(quote.itemCount()).isEqualTo(1);
        assertThat(quote.ready()).isFalse();
    }

    @Test
    void an_empty_cart_costs_nothing_and_cannot_be_checked_out() {
        var quote = CartQuote.of(List.of(), CATALOG);

        assertThat(quote.total()).isEqualTo(Money.zero("ARS"));
        assertThat(quote.ready()).isFalse();
    }

    @Test
    void a_line_holds_1_to_10_units_of_a_product() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CartLine("cpu", 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new CartLine("cpu", 11));
        assertThatIllegalArgumentException().isThrownBy(() -> new CartLine(" ", 1));
        assertThat(new CartLine("cpu", 10).quantity()).isEqualTo(10);
    }
}
