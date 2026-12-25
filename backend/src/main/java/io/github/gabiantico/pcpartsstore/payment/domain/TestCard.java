package io.github.gabiantico.pcpartsstore.payment.domain;

import io.github.gabiantico.pcpartsstore.shared.domain.LocalizedText;
import java.util.Arrays;
import java.util.Optional;

/**
 * The cards a customer can pay with: the orchestrator's test tokens, by name. There are no card fields and no
 * card data, ever (D-011). Each one shows a different path of the payment.
 */
public enum TestCard {
    APPROVED(
            "approved",
            new LocalizedText("Approved", "Aprobada"),
            new LocalizedText("The payment is authorized.", "El pago se autoriza."),
            "tok_approved"),
    INSUFFICIENT_FUNDS(
            "insufficient-funds",
            new LocalizedText("Insufficient funds", "Fondos insuficientes"),
            new LocalizedText(
                    "The issuer declines it: try another card.", "El banco la rechaza: probá con otra tarjeta."),
            "tok_declined_insufficient_funds"),
    CARD_BLOCKED(
            "card-blocked",
            new LocalizedText("Card blocked", "Tarjeta bloqueada"),
            new LocalizedText("The issuer declines it as blocked.", "El banco la rechaza porque está bloqueada."),
            "tok_declined_card_blocked"),
    PROCESSOR_DOWN(
            "processor-down",
            new LocalizedText("Processor down", "Procesador caído"),
            new LocalizedText(
                    "No processor is available, so nothing is charged.",
                    "No hay ningún procesador disponible, así que no se cobra nada."),
            "tok_processor_unavailable"),
    FAILOVER(
            "failover",
            new LocalizedText("Failover", "Cambio de procesador"),
            new LocalizedText(
                    "The first processor is down; the orchestrator tries the next one, which approves.",
                    "El primer procesador está caído; el orquestador prueba con el siguiente, que aprueba."),
            "tok_alpha_unavailable"),
    TIMEOUT(
            "timeout",
            new LocalizedText("Timeout", "Sin respuesta"),
            new LocalizedText(
                    "The processor does not answer in time: the payment is unknown until the orchestrator finds out.",
                    "El procesador no contesta a tiempo: el resultado no se conoce hasta que el orquestador lo averigua."),
            "tok_processor_timeout");

    private final String id;
    private final LocalizedText label;
    private final LocalizedText description;
    private final String token;

    TestCard(String id, LocalizedText label, LocalizedText description, String token) {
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

    public LocalizedText label() {
        return label;
    }

    public LocalizedText description() {
        return description;
    }

    /** The orchestrator's payment method token. */
    public String token() {
        return token;
    }
}
