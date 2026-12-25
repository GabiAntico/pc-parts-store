package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfiguredPaymentOptionsTests {

    @Test
    void offers_mercado_pago_with_its_public_key() {
        assertThat(new ConfiguredPaymentOptions(" test-public-key\n").mercadoPagoPublicKey())
                .contains("test-public-key");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void does_not_offer_it_without_one(String key) {
        assertThat(new ConfiguredPaymentOptions(key).mercadoPagoPublicKey()).isEmpty();
    }
}
