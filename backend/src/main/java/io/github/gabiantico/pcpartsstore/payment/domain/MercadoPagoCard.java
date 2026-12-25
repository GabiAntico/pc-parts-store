package io.github.gabiantico.pcpartsstore.payment.domain;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A card entered in Mercado Pago's form, in the customer's browser: its brand, and the one-use token that stands for
 * it. The orchestrator takes it as {@code mp:<brand>:<token>} and sends it only to Mercado Pago (D-031).
 *
 * @param brand as Mercado Pago names it, such as {@code visa} or {@code master}
 */
public record MercadoPagoCard(String brand, String cardToken) implements Card {

    public static final String BRAND = "[a-z0-9_]{2,20}";
    public static final String CARD_TOKEN = "[A-Za-z0-9]{32,33}";

    private static final Pattern TOKEN = Pattern.compile("mp:(?<brand>" + BRAND + "):(?<card>" + CARD_TOKEN + ")");

    public MercadoPagoCard {
        if (!brand.matches(BRAND) || !cardToken.matches(CARD_TOKEN)) {
            throw new IllegalArgumentException("Not a card of Mercado Pago's form.");
        }
    }

    public static Optional<MercadoPagoCard> byToken(String token) {
        var matcher = TOKEN.matcher(token);
        return matcher.matches()
                ? Optional.of(new MercadoPagoCard(matcher.group("brand"), matcher.group("card")))
                : Optional.empty();
    }

    @Override
    public String token() {
        return "mp:" + brand + ":" + cardToken;
    }

    /** Keeps the token out of logs and error messages. */
    @Override
    public String toString() {
        return "MercadoPagoCard[brand=" + brand + "]";
    }
}
