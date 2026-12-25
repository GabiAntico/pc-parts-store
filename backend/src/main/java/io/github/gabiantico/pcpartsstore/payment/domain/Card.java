package io.github.gabiantico.pcpartsstore.payment.domain;

import java.util.Optional;

/**
 * What a customer pays with: one of the orchestrator's test cards, or a card entered in Mercado Pago's own form. The
 * store never sees a card's number, date or code (D-011, D-031).
 */
public sealed interface Card permits TestCard, MercadoPagoCard {

    /** The orchestrator's payment method token: all the store keeps of the card. */
    String token();

    static Optional<Card> byToken(String token) {
        return TestCard.byToken(token).<Card>map(card -> card).or(() -> MercadoPagoCard.byToken(token));
    }
}
