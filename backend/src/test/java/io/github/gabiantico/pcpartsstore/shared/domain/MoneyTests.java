package io.github.gabiantico.pcpartsstore.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void adds_up_in_one_currency_only() {
        assertThat(new Money(150, "ARS").plus(new Money(250, "ARS"))).isEqualTo(new Money(400, "ARS"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(150, "ARS").plus(new Money(1, "USD")));
    }

    @Test
    void multiplies_by_a_quantity() {
        assertThat(new Money(89_999_900, "ARS").times(3)).isEqualTo(new Money(269_999_700, "ARS"));
        assertThat(new Money(89_999_900, "ARS").times(0)).isEqualTo(Money.zero("ARS"));
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(1, "ARS").times(-1));
    }

    @Test
    void never_overflows_silently() {
        assertThatThrownBy(() -> new Money(Long.MAX_VALUE, "ARS").times(2)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> new Money(Long.MAX_VALUE, "ARS").plus(new Money(1, "ARS")))
                .isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "ars", "AR", "ARSS", "A1S"})
    void has_an_iso_4217_currency(String currency) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Money(100, currency));
    }
}
