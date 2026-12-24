package io.github.gabiantico.pcpartsstore.payment.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * The cards a customer can pay with: the orchestrator's test tokens, by name. There are no card fields and no
 * card data, ever (D-011). Each one shows a different path of the payment.
 */
public enum TestCard {
    APPROVED("approved", "Approved", "The payment is authorized.", "tok_approved"),
    INSUFFICIENT_FUNDS(
            "insufficient-funds",
            "Insufficient funds",
            "The issuer declines it: try another card.",
            "tok_declined_insufficient_funds"),
    CARD_BLOCKED("card-blocked", "Card blocked", "The issuer declines it as blocked.", "tok_declined_card_blocked"),
    PROCESSOR_DOWN(
            "processor-down",
            "Processor down",
            "No processor is available, so nothing is charged.",
            "tok_processor_unavailable"),
    FAILOVER(
            "failover",
            "Failover",
            "The first processor is down; the orchestrator tries the next one, which approves.",
            "tok_alpha_unavailable"),
    TIMEOUT(
            "timeout",
            "Timeout",
            "The processor does not answer in time: the payment is unknown until the orchestrator finds out.",
            "tok_processor_timeout");

    private final String id;
    private final String label;
    private final String description;
    private final String token;

    TestCard(String id, String label, String description, String token) {
        this.id = id;
        this.label = label;
        this.description = description;
        this.token = token;
    }

    public static Optional<TestCard> byId(String id) {
        return Arrays.stream(values()).filter(card -> card.id.equals(id)).findFirst();
    }

    public static Optional<TestCard> byToken(String token) {
        return Arrays.stream(values()).filter(card -> card.token.equals(token)).findFirst();
    }

    /** How the API and the page name it, such as {@code insufficient-funds}. */
    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** The orchestrator's payment method token. */
    public String token() {
        return token;
    }
}
