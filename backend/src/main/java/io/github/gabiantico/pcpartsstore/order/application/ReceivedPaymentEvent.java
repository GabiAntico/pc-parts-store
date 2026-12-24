package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.util.UUID;

/**
 * An event the orchestrator delivered about one of the store's payments, its signature already checked.
 *
 * @param eventId the same on every delivery of the event
 * @param number 1, 2, 3… per payment, in the order the changes happened
 * @param reference the store's order number, such as PCPS-001042, or null
 * @param refundedAmount everything refunded from the payment so far, in minor units
 * @param amount the payment's amount
 */
public record ReceivedPaymentEvent(
        UUID eventId,
        String type,
        int number,
        UUID paymentId,
        String reference,
        PaymentStatus status,
        String statusReason,
        long refundedAmount,
        Money amount) {}
