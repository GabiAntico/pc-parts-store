package io.github.gabiantico.pcpartsstore.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class CardTests {

    /** Not a real card token: Mercado Pago's have 32 letters and digits, or 33 for a pseudotoken. */
    private static final String CARD_TOKEN = "a".repeat(32);

    @Test
    void a_mercado_pago_card_is_read_back_from_its_token() {
        var card = new MercadoPagoCard("visa", CARD_TOKEN);

        assertThat(card.token()).isEqualTo("mp:visa:" + CARD_TOKEN);
        assertThat(Card.byToken(card.token())).contains(card);
    }

    @ParameterizedTest
    @EnumSource
    void a_test_card_is_read_back_from_its_token(TestCard card) {
        assertThat(Card.byToken(card.token())).contains(card);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"", "tok_something_else", "mp:visa:short", "mp:VISA:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "mp:visa:"
            })
    void any_other_token_is_no_card(String token) {
        assertThat(Card.byToken(token)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"Visa, 32", "v, 32", "visa:x, 32", "visa, 31", "visa, 34"})
    void a_card_mercado_pago_would_not_send_is_refused(String brand, int length) {
        assertThatIllegalArgumentException().isThrownBy(() -> new MercadoPagoCard(brand, "a".repeat(length)));
    }

    @Test
    void its_token_stays_out_of_the_logs() {
        assertThat(new MercadoPagoCard("visa", CARD_TOKEN).toString()).doesNotContain(CARD_TOKEN);
    }

    /** The order keeps it in a column of 64 characters. */
    @Test
    void the_longest_token_fits_in_the_order() {
        assertThat(new MercadoPagoCard("a".repeat(20), "a".repeat(33)).token()).hasSizeLessThanOrEqualTo(64);
    }
}
