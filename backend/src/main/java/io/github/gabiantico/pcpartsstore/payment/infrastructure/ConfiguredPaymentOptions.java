package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import io.github.gabiantico.pcpartsstore.payment.application.PaymentOptions;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The payment options, from the environment ({@code MERCADOPAGO_PUBLIC_KEY}). */
@Component
class ConfiguredPaymentOptions implements PaymentOptions {

    private final Optional<String> mercadoPagoPublicKey;

    ConfiguredPaymentOptions(@Value("${store.mercado-pago.public-key:}") String mercadoPagoPublicKey) {
        this.mercadoPagoPublicKey = Optional.of(mercadoPagoPublicKey.strip()).filter(key -> !key.isEmpty());
    }

    @Override
    public Optional<String> mercadoPagoPublicKey() {
        return mercadoPagoPublicKey;
    }
}
