package io.github.gabiantico.pcpartsstore.order.web;

import io.github.gabiantico.pcpartsstore.cart.domain.CartLine;
import io.github.gabiantico.pcpartsstore.order.application.CheckoutService;
import io.github.gabiantico.pcpartsstore.order.application.OneCardException;
import io.github.gabiantico.pcpartsstore.order.application.PlaceOrderCommand;
import io.github.gabiantico.pcpartsstore.order.application.UnknownTestCardException;
import io.github.gabiantico.pcpartsstore.order.domain.Customer;
import io.github.gabiantico.pcpartsstore.order.domain.ShippingAddress;
import io.github.gabiantico.pcpartsstore.payment.domain.Card;
import io.github.gabiantico.pcpartsstore.payment.domain.MercadoPagoCard;
import io.github.gabiantico.pcpartsstore.payment.domain.TestCard;
import io.github.gabiantico.pcpartsstore.shared.domain.Language;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Checkout")
class OrderController {

    private final CheckoutService checkout;

    OrderController(CheckoutService checkout) {
        this.checkout = checkout;
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Places an order and pays for it with one card",
            description = "The browser chooses the order's id when the checkout opens, a random UUID (version 4):"
                    + " whoever has it can read the order, so anything else is 400 checkout.invalid_order_id. Sending it again returns the"
                    + " same order (200) and never charges twice; with other products, customer, address or card it"
                    + " is 409 checkout.order_exists. A new order is 201: paid, payment_failed (the stock is back),"
                    + " payment_pending (the payment is unknown), or awaiting_payment when the orchestrator did not"
                    + " answer, which sending the request again completes. A cart that changed is 409"
                    + " checkout.cart_not_ready. The card is a testCard, by its id, or a mercadoPago one, with its brand"
                    + " and the one-use token of Mercado Pago's form: both or none is 400 checkout.one_card.")
    ResponseEntity<OrderResponse> place(
            @PathVariable UUID id, @Valid @RequestBody PlaceOrderRequest request, Language language) {
        var placed = checkout.place(request.toCommand(id));
        return ResponseEntity.status(placed.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(OrderResponse.from(placed.order(), language));
    }

    @PostMapping("/{id}/payment")
    @Operation(
            summary = "Asks again for the payment of an order that waits for it",
            description =
                    "With the card the order was placed with and the same key, so it never charges twice. An order"
                            + " that is not awaiting_payment or payment_pending is returned as it is. Unknown ids are 404"
                            + " order.not_found.")
    ResponseEntity<OrderResponse> payAgain(@PathVariable UUID id, Language language) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(OrderResponse.from(checkout.payAgain(id), language));
    }

    @GetMapping("/{id}")
    @Operation(summary = "An order, by the id its browser chose", description = "Unknown ids are 404 order.not_found.")
    ResponseEntity<OrderResponse> order(@PathVariable UUID id, Language language) {
        // The customer's name, email and address: never kept by a cache.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(OrderResponse.from(checkout.order(id), language));
    }

    record PlaceOrderRequest(
            @NotNull @Valid CustomerRequest customer,
            @NotNull @Valid AddressRequest shippingAddress,
            @NotNull @Size(min = 1, max = 50) List<@NotNull @Valid LineRequest> lines,
            @Size(max = 40) String testCard,
            @Valid MercadoPagoRequest mercadoPago) {

        PlaceOrderCommand toCommand(UUID id) {
            return new PlaceOrderCommand(
                    id,
                    new Customer(customer.name().strip(), customer.email().strip()),
                    new ShippingAddress(
                            shippingAddress.line1().strip(),
                            shippingAddress.line2() == null
                                    ? null
                                    : shippingAddress.line2().strip(),
                            shippingAddress.city().strip(),
                            shippingAddress.province().strip(),
                            shippingAddress.postalCode().strip().toUpperCase(Locale.ROOT)),
                    lines.stream()
                            .map(line -> new CartLine(line.product(), line.quantity()))
                            .toList(),
                    card());
        }

        private Card card() {
            if ((testCard == null) == (mercadoPago == null)) {
                throw new OneCardException();
            }
            return mercadoPago != null
                    ? new MercadoPagoCard(mercadoPago.brand(), mercadoPago.token())
                    : TestCard.byId(testCard).orElseThrow(UnknownTestCardException::new);
        }
    }

    record MercadoPagoRequest(
            @NotNull @Pattern(regexp = MercadoPagoCard.BRAND)
            String brand,

            @NotNull @Pattern(regexp = MercadoPagoCard.CARD_TOKEN)
            String token) {}

    record CustomerRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email) {}

    /** An address in Argentina; {@code postalCode} is the old four digits or the new CPA, such as X5000ABC. */
    record AddressRequest(
            @NotBlank @Size(max = 200) String line1,
            @Size(max = 200) String line2,
            @NotBlank @Size(max = 100) String city,
            @NotBlank @Size(max = 100) String province,

            @NotBlank @Pattern(regexp = "\\s*([0-9]{4}|[A-Za-z][0-9]{4}[A-Za-z]{3})\\s*")
            String postalCode) {}

    record LineRequest(
            @NotBlank @Size(max = 120) String product,
            @Min(1) @Max(CartLine.MAX_QUANTITY) int quantity) {}
}
