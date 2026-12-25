package io.github.gabiantico.pcpartsstore.payment.web;

import io.github.gabiantico.pcpartsstore.payment.application.PaymentOptions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payment-options")
@Tag(name = "Checkout")
class PaymentOptionsController {

    private final PaymentOptions options;

    PaymentOptionsController(PaymentOptions options) {
        this.options = options;
    }

    @GetMapping
    @Operation(
            summary = "What the store offers to pay with, besides the test cards",
            description = "mercadoPago is null when the store has no key for its card form. The key is public: the form"
                    + " needs it in the browser.")
    PaymentOptionsResponse paymentOptions() {
        return new PaymentOptionsResponse(
                options.mercadoPagoPublicKey().map(MercadoPagoOption::new).orElse(null));
    }

    record PaymentOptionsResponse(MercadoPagoOption mercadoPago) {}

    record MercadoPagoOption(String publicKey) {}
}
