package io.github.gabiantico.pcpartsstore.payment.application;

import java.util.Optional;

/** What the store offers to pay with, besides the test cards. */
public interface PaymentOptions {

    /**
     * The key Mercado Pago's form needs in the browser, which is public by design. Without one the store does not
     * offer Mercado Pago (D-031).
     */
    Optional<String> mercadoPagoPublicKey();
}
