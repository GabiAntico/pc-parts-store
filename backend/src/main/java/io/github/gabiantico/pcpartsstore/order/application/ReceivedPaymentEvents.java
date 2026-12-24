package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.PaymentEventOutcome;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** The events the orchestrator delivered, by id: it delivers at least once (D-021). */
public interface ReceivedPaymentEvents {

    /**
     * Keeps an event, in the caller's transaction.
     *
     * @param orderId the order it is about, or null when it is about none
     * @return false when it was already kept: a repeat to drop
     */
    boolean add(ReceivedPaymentEvent event, UUID orderId, String outcome, Instant receivedAt);

    /** Whether the event was already received. */
    boolean contains(UUID eventId);

    /** The payment in conflict of each of these orders that has one, by order. */
    Map<UUID, UUID> conflicts(Collection<UUID> orderIds);

    /** The orders with a payment in conflict. */
    List<UUID> ordersInConflict();

    /** Whether the order had a payment in conflict that is resolved. */
    boolean hadConflict(UUID orderId);

    /** Marks the order's conflicts as resolved, in the caller's transaction or in one of its own. */
    void resolveConflicts(UUID orderId);

    /** How an event that is not about any of the store's orders is kept. */
    String NOT_OURS = "not_ours";

    /** How an event that contradicted its order is kept once the order followed the orchestrator's answer. */
    String ASKED = "asked";

    static String outcome(PaymentEventOutcome outcome) {
        return outcome.name().toLowerCase(Locale.ROOT);
    }
}
