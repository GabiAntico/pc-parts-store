package io.github.gabiantico.pcpartsstore.cart.domain;

import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import io.github.gabiantico.pcpartsstore.shared.domain.Store;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A cart priced by the store, never by the browser: the catalog's current prices and stock decide each line.
 * The total adds up the available lines; the cart is ready for checkout only when every line is available.
 */
public record CartQuote(List<QuotedLine> lines, Money total, boolean ready) {

    public CartQuote {
        lines = List.copyOf(lines);
    }

    /** Prices {@code lines} with {@code products}, the catalog's products by slug. */
    public static CartQuote of(List<CartLine> lines, Map<String, Product> products) {
        var quoted = lines.stream()
                .map(line -> quote(line, Optional.ofNullable(products.get(line.productSlug()))))
                .toList();
        var total =
                quoted.stream().flatMap(line -> line.total().stream()).reduce(Money.zero(Store.CURRENCY), Money::plus);
        var ready = !quoted.isEmpty() && quoted.stream().allMatch(line -> line.status() == LineStatus.AVAILABLE);
        return new CartQuote(quoted, total, ready);
    }

    /** How many units the available lines add up to. */
    public int itemCount() {
        return lines.stream()
                .filter(line -> line.status() == LineStatus.AVAILABLE)
                .mapToInt(QuotedLine::quantity)
                .sum();
    }

    private static QuotedLine quote(CartLine line, Optional<Product> product) {
        var status = product.map(found -> {
                    if (found.stock() == 0) {
                        return LineStatus.OUT_OF_STOCK;
                    }
                    return found.stock() < line.quantity() ? LineStatus.NOT_ENOUGH_STOCK : LineStatus.AVAILABLE;
                })
                .orElse(LineStatus.NOT_FOUND);
        return new QuotedLine(line.productSlug(), product, line.quantity(), status);
    }
}
