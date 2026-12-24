package io.github.gabiantico.pcpartsstore.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTests {

    @Test
    void is_minor_units_of_a_currency() {
        var price = new Money(125_000_050, "ARS");

        assertThat(price.amount()).isEqualTo(125_000_050);
        assertThat(price.currency()).isEqualTo("ARS");
        assertThat(new Money(0, "USD").amount()).isZero();
    }

    @Test
    void is_never_negative() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(-1, "ARS"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "ars", "AR", "ARSS", "A1S"})
    void has_an_iso_4217_currency(String currency) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, currency));
    }
}
