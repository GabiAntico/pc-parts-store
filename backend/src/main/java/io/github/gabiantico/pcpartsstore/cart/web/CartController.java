package io.github.gabiantico.pcpartsstore.cart.web;

import io.github.gabiantico.pcpartsstore.cart.application.CartService;
import io.github.gabiantico.pcpartsstore.cart.domain.CartLine;
import io.github.gabiantico.pcpartsstore.cart.domain.CartQuote;
import io.github.gabiantico.pcpartsstore.cart.domain.LineStatus;
import io.github.gabiantico.pcpartsstore.cart.domain.QuotedLine;
import io.github.gabiantico.pcpartsstore.catalog.domain.Product;
import io.github.gabiantico.pcpartsstore.shared.web.MoneyResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "Cart", description = "The cart lives in the browser; the store prices it.")
class CartController {

    /** More lines than the catalog's products would be a mistake or abuse. */
    static final int MAX_LINES = 50;

    private final CartService carts;

    CartController(CartService carts) {
        this.carts = carts;
    }

    @PostMapping("/quote")
    @Operation(
            summary = "Prices a cart with the current prices and stock",
            description = "Each line says whether it can be bought: available, not_enough_stock, out_of_stock or"
                    + " not_found. The total adds up the available lines; ready is true when every line is"
                    + " available. Two lines for one product get 400 (cart.duplicate_product).")
    QuoteResponse quote(@Valid @RequestBody QuoteRequest request) {
        var lines = request.lines().stream()
                .map(line -> new CartLine(line.product(), line.quantity()))
                .toList();
        return QuoteResponse.from(carts.quote(lines));
    }

    record QuoteRequest(
            @NotNull @Size(min = 1, max = MAX_LINES) List<@NotNull @Valid LineRequest> lines) {}

    record LineRequest(
            @NotBlank @Size(max = 120) String product,
            @Min(1) @Max(CartLine.MAX_QUANTITY) int quantity) {}

    record QuoteResponse(List<LineResponse> lines, MoneyResponse total, int itemCount, boolean ready) {
        static QuoteResponse from(CartQuote quote) {
            return new QuoteResponse(
                    quote.lines().stream().map(LineResponse::from).toList(),
                    MoneyResponse.from(quote.total()),
                    quote.itemCount(),
                    quote.ready());
        }
    }

    /** {@code product} is null when the product is no longer in the catalog; {@code total} unless available. */
    record LineResponse(String slug, ProductResponse product, int quantity, String status, MoneyResponse total) {
        static LineResponse from(QuotedLine line) {
            return new LineResponse(
                    line.productSlug(),
                    line.product().map(ProductResponse::from).orElse(null),
                    line.quantity(),
                    status(line.status()),
                    line.total().map(MoneyResponse::from).orElse(null));
        }

        private static String status(LineStatus status) {
            return status.name().toLowerCase(Locale.ROOT);
        }
    }

    record ProductResponse(String slug, String name, String brand, MoneyResponse price, int stock) {
        static ProductResponse from(Product product) {
            return new ProductResponse(
                    product.slug(),
                    product.name(),
                    product.brand(),
                    MoneyResponse.from(product.price()),
                    product.stock());
        }
    }
}
