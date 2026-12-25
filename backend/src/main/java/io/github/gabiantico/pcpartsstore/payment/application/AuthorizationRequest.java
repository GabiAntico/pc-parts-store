package io.github.gabiantico.pcpartsstore.payment.application;

import io.github.gabiantico.pcpartsstore.shared.domain.Money;

/**
 * A payment to authorize: the money is held, and captured later (docs/PRODUCT.md).
 *
 * @param reference the store's own id for what is paid, shown in the orchestrator's panel
 * @param idempotencyKey the same for every try of this payment, so a retry never charges twice (D-011)
 */
public record AuthorizationRequest(Money amount, String paymentMethodToken, String reference, String idempotencyKey) {

    /** Keeps the card's token, and the order's id in the key (D-019), out of logs and error messages. */
    @Override
    public String toString() {
        return "AuthorizationRequest[amount=" + amount + ", reference=" + reference + "]";
    }
}
