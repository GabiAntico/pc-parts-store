package io.github.gabiantico.pcpartsstore.order.domain;

/** What an event about an order's payment did to the order. */
public enum PaymentEventOutcome {
    /** The order moved forward with it. */
    APPLIED,
    /** Nothing new: a repeat, an event older than one already applied, or a status the order is at or past. */
    ALREADY_KNOWN,
    /**
     * A status the order can neither move to nor has passed, such as an authorized payment for an order whose
     * payment failed: the order and its payment disagree. The store asks the orchestrator for the payment.
     */
    CONFLICT
}
