package io.github.gabiantico.pcpartsstore.order.web;

import io.github.gabiantico.pcpartsstore.order.application.PaymentEventService;
import io.github.gabiantico.pcpartsstore.order.application.ReceivedPaymentEvent;
import io.github.gabiantico.pcpartsstore.order.application.WebhooksUnavailableException;
import io.github.gabiantico.pcpartsstore.payment.application.WebhookVerifier;
import io.github.gabiantico.pcpartsstore.payment.application.WebhookVerifier.Verification;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;
import io.github.gabiantico.pcpartsstore.shared.application.UnauthorizedException;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Where the orchestrator delivers its events about the store's payments (D-021). */
@RestController
@Tag(name = "Webhooks")
class PaymentWebhookController {

    private final WebhookVerifier verifier;
    private final PaymentEventService events;
    private final JsonMapper json;

    PaymentWebhookController(WebhookVerifier verifier, PaymentEventService events, JsonMapper json) {
        this.verifier = verifier;
        this.events = events;
        this.json = json;
    }

    @PostMapping(path = "/api/v1/webhooks/payments", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Receives an event of the payment orchestrator",
            description = "Signed as Standard Webhooks says: an unsigned, badly signed or older than five minutes"
                    + " delivery is 401 webhook.invalid_signature. 204 once applied, or when it is a repeat. 503"
                    + " when it cannot be applied now (no secret, an order changing): the orchestrator retries.")
    ResponseEntity<Void> receive(
            @RequestHeader(name = "webhook-id", required = false) String id,
            @RequestHeader(name = "webhook-timestamp", required = false) String timestamp,
            @RequestHeader(name = "webhook-signature", required = false) String signature,
            // As it arrived: the signature covers these exact bytes.
            @RequestBody String body) {
        if (!verifier.isConfigured()) {
            throw WebhooksUnavailableException.notConfigured();
        }
        if (verifier.verify(id, timestamp, signature, body) != Verification.VALID) {
            throw new InvalidSignatureException();
        }
        events.receive(event(id, body));
        return ResponseEntity.noContent().build();
    }

    /** The longest event type the inbox keeps (V4). */
    private static final int MAX_TYPE = 40;

    private ReceivedPaymentEvent event(String id, String body) {
        WebhookEvent event;
        try {
            event = json.readValue(body, WebhookEvent.class);
        } catch (JacksonException exception) {
            throw new MalformedEventException();
        }
        // Signed by the orchestrator, but still checked: an event the store cannot keep is a final 400, never a 500
        // that the orchestrator would deliver again for a day.
        if (event.id() == null
                || !event.id().toString().equals(id)
                || event.type() == null
                || event.type().length() > MAX_TYPE
                || event.number() < 1
                || event.data() == null
                || event.data().paymentId() == null
                || event.data().refundedAmount() < 0) {
            throw new MalformedEventException();
        }
        var data = event.data();
        var status = PaymentStatus.fromOrchestrator(data.status()).orElseThrow(MalformedEventException::new);
        Money amount;
        try {
            amount = new Money(data.amount(), data.currency());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new MalformedEventException();
        }
        return new ReceivedPaymentEvent(
                event.id(),
                event.type(),
                event.number(),
                data.paymentId(),
                data.reference(),
                status,
                data.statusReason(),
                data.refundedAmount(),
                amount);
    }

    /** The event, as the orchestrator sends it (its PaymentEventPayload): the fields the store reads. */
    record WebhookEvent(UUID id, String type, int number, Instant occurredAt, Data data) {}

    record Data(
            UUID paymentId,
            String reference,
            String status,
            long amount,
            String currency,
            long refundedAmount,
            String statusReason) {}

    static final class InvalidSignatureException extends UnauthorizedException {
        InvalidSignatureException() {
            super("webhook.invalid_signature", "The delivery is not signed by the orchestrator, or is too old.");
        }
    }

    static final class MalformedEventException extends InvalidRequestException {
        MalformedEventException() {
            super("webhook.malformed", "The event is not one the store can read.");
        }
    }
}
