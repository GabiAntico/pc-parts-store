package io.github.gabiantico.pcpartsstore.payment.application;

/** Checks that a webhook comes from the orchestrator, as the Standard Webhooks specification says (D-021). */
public interface WebhookVerifier {

    /** Whether the store has its webhook secret: without it, no webhook can be trusted. */
    boolean isConfigured();

    /**
     * Checks the headers of a delivery against its body, exactly as it arrived.
     *
     * @param id the {@code webhook-id} header
     * @param timestamp the {@code webhook-timestamp} header, in Unix seconds
     * @param signatures the {@code webhook-signature} header: one or more {@code v1,<base64>}, separated by spaces
     */
    Verification verify(String id, String timestamp, String signatures, String body);

    enum Verification {
        VALID,
        /** Signed with another secret, or changed on the way. */
        BAD_SIGNATURE,
        /** More than five minutes away from now: a replay, or a clock far off. */
        TOO_OLD,
        /** A header is missing or unreadable. */
        MALFORMED
    }
}
