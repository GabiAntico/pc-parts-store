package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.order.domain.Order;
import io.github.gabiantico.pcpartsstore.order.domain.OrderStatus;
import io.github.gabiantico.pcpartsstore.order.domain.PaymentEventOutcome;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Answered;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentGateway;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Applies the events the orchestrator delivers about the store's payments (D-021). They come at least once and in
 * any order: a repeat is dropped by its id, an old one changes nothing, a newer one moves the order forward, and
 * when one contradicts the order the store asks the orchestrator for the payment.
 */
@Service
public class PaymentEventService {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventService.class);

    /** The store's references: its order numbers (D-019). */
    private static final Pattern REFERENCE = Pattern.compile("PCPS-(\\d{6,18})");

    /**
     * The orchestrator sends in parallel whatever is due, so the events of one order can arrive together: each try,
     * at least one of them is applied. With more than these, the last ones are delivered again.
     */
    private static final int TRIES = 5;

    private final OrderRepository orders;
    private final ReceivedPaymentEvents received;
    private final OrderPayments payments;
    private final PaymentGateway gateway;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final TransactionTemplate readOnly;

    PaymentEventService(
            OrderRepository orders,
            ReceivedPaymentEvents received,
            OrderPayments payments,
            PaymentGateway gateway,
            Clock clock,
            PlatformTransactionManager transactions) {
        this.orders = orders;
        this.received = received;
        this.payments = payments;
        this.gateway = gateway;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactions);
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
    }

    /**
     * Applies an event, at most once.
     *
     * @throws WebhooksUnavailableException when it cannot be applied now, so the orchestrator delivers it again:
     *     nothing is kept
     */
    public void receive(ReceivedPaymentEvent event) {
        for (var attempt = 1; ; attempt++) {
            try {
                receiveOnce(event);
                return;
            } catch (OptimisticLockingFailureException exception) {
                // Another answer about the order was saved first: this one goes on top of it.
                if (attempt == TRIES) {
                    throw WebhooksUnavailableException.tryLater("The order changed while the event was applied.");
                }
            }
        }
    }

    private void receiveOnce(ReceivedPaymentEvent event) {
        if (Boolean.TRUE.equals(readOnly.execute(status -> received.contains(event.eventId())))) {
            return; // A repeat.
        }
        var order = readOnly.execute(status -> orderFor(event));
        if (order.isEmpty()) {
            log.warn("Payment event {} ({}) is about no order of the store", event.eventId(), event.reference());
            transaction.executeWithoutResult(
                    status -> received.add(event, null, ReceivedPaymentEvents.NOT_OURS, clock.instant()));
            return;
        }
        var id = order.get().id();
        var outcome = payments.change(id, current -> apply(current, event));
        if (outcome == PaymentEventOutcome.CONFLICT) {
            askAbout(id, event);
        }
    }

    private PaymentEventOutcome apply(Order order, ReceivedPaymentEvent event) {
        var outcome = order.paymentEvent(
                event.paymentId(),
                event.status(),
                event.statusReason(),
                event.refundedAmount(),
                event.number(),
                clock.instant());
        // A conflict changed nothing, and is kept only once the orchestrator has said how it ends (askAbout): if it
        // cannot say, the event is delivered again.
        if (outcome != PaymentEventOutcome.CONFLICT) {
            keep(event, order, ReceivedPaymentEvents.outcome(outcome));
        }
        log.info(
                "Payment event {} #{} ({}) for {}: {}",
                event.type(),
                event.number(),
                event.eventId(),
                order.reference(),
                outcome);
        return outcome;
    }

    /** In the transaction that applies the event. */
    private void keep(ReceivedPaymentEvent event, Order order, String outcome) {
        if (!received.add(event, order.id(), outcome, clock.instant())) {
            // The same event, delivered twice at once: the other delivery applies it.
            throw new OptimisticLockingFailureException("Payment event " + event.eventId() + " is being applied");
        }
    }

    /**
     * The order and its payment disagree: the payment as the orchestrator has it now is the truth. If the
     * orchestrator cannot say, nothing is kept and the event is delivered again later. If the order cannot follow
     * the payment, the event is kept as a conflict for the back office: the payment may hold money for an order that
     * failed (D-024).
     *
     * @throws WebhooksUnavailableException when the orchestrator cannot be asked
     */
    private void askAbout(UUID orderId, ReceivedPaymentEvent event) {
        if (!(gateway.payment(event.paymentId()) instanceof Answered answered)) {
            throw WebhooksUnavailableException.tryLater("The orchestrator could not be asked about the payment.");
        }
        var followed = payments.change(orderId, current -> {
            var follows = current.paymentAnswered(
                            answered.paymentId(),
                            answered.status(),
                            answered.statusReason(),
                            answered.refundedAmount(),
                            clock.instant())
                    // Or the order already is where the payment says.
                    || OrderStatus.forPayment(answered.status())
                            .filter(status -> status == current.status())
                            .isPresent();
            // The order ended with nothing sold, and the payment holds nothing: they agree, whatever came before.
            var agreed =
                    BackOfficeOrder.endedUnpaid(current) && answered.status().holdsNoMoney();
            if (agreed) {
                received.resolveConflicts(orderId);
            }
            keep(
                    event,
                    current,
                    follows || agreed
                            ? ReceivedPaymentEvents.ASKED
                            : ReceivedPaymentEvents.outcome(PaymentEventOutcome.CONFLICT));
            return follows || agreed;
        });
        if (!followed) {
            log.error(
                    "Payment {} is {} in the orchestrator, which its order cannot follow: look at it",
                    answered.paymentId(),
                    answered.status());
        }
    }

    /**
     * The order the event is about: by its payment, or by the reference while the order has not heard from the
     * orchestrator yet. One for another amount, or already paid by another payment, is not this payment's order.
     */
    private Optional<Order> orderFor(ReceivedPaymentEvent event) {
        var byPayment = orders.findByPayment(event.paymentId());
        if (byPayment.isPresent()) {
            return byPayment;
        }
        var matcher = event.reference() == null ? null : REFERENCE.matcher(event.reference());
        if (matcher == null || !matcher.matches()) {
            return Optional.empty();
        }
        return orders.findByNumber(Long.parseLong(matcher.group(1)))
                .filter(order -> order.paymentId().isEmpty())
                .filter(order -> order.total().equals(event.amount()));
    }
}
