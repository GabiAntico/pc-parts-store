package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.PaymentEventOutcome;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** The events the orchestrator delivered, by id: it delivers at least once (D-021). */
public interface ReceivedPaymentEvents {

    /**
     * Keeps an event, in the caller's transaction.
     *
     * @return false when it was already kept: a repeat to drop
     */
    boolean add(ReceivedPaymentEvent event, String outcome, Instant receivedAt);

    /** Whether the event was already received. */
    boolean contains(UUID eventId);

    /** How an event that is not about any of the store's orders is kept. */
    String NOT_OURS = "not_ours";

    /** How an event that contradicted its order is kept once the order followed the orchestrator's answer. */
    String ASKED = "asked";

    static String outcome(PaymentEventOutcome outcome) {
        return outcome.name().toLowerCase(Locale.ROOT);
    }
}
