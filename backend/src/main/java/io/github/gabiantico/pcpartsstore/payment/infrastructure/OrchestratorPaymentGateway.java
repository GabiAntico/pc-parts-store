package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationRequest;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Answered;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Unanswered;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentGateway;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse;
import org.springframework.web.client.RestClientException;

/** The orchestrator's payments API over HTTP, as a merchant integrates it (D-011, D-019). */
@Component
@EnableConfigurationProperties(OrchestratorProperties.class)
class OrchestratorPaymentGateway implements PaymentGateway {

    static final String API_KEY_HEADER = "X-Api-Key";
    static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private static final Logger log = LoggerFactory.getLogger(OrchestratorPaymentGateway.class);

    private final boolean configured;
    private final RestClient http;

    OrchestratorPaymentGateway(RestClient.Builder builder, OrchestratorProperties properties) {
        configured = properties.hasApiKey();
        var client = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        var requests = new JdkClientHttpRequestFactory(client);
        requests.setReadTimeout(properties.readTimeout());
        http = builder.baseUrl(properties.baseUrl().toString())
                .requestFactory(requests)
                .defaultHeaders(headers -> {
                    if (configured) {
                        headers.set(API_KEY_HEADER, properties.apiKey());
                    }
                })
                .build();
    }

    @Override
    public boolean isConfigured() {
        return configured;
    }

    @Override
    public AuthorizationResult authorize(AuthorizationRequest request) {
        var body = new CreatePayment(
                request.amount().amount(),
                request.amount().currency(),
                request.paymentMethodToken(),
                request.reference());
        try {
            return http.post()
                    .uri("/api/v1/payments")
                    .header(IDEMPOTENCY_KEY_HEADER, request.idempotencyKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .exchange((sent, response) -> answer(response, request.reference()));
        } catch (RestClientException exception) {
            // Down, unreachable, or no answer in time: the payment may exist. A retry with the key finds out.
            log.warn(
                    "No answer from the orchestrator for the payment of {}: {}",
                    request.reference(),
                    exception.getMessage());
            return new Unanswered("no_answer");
        }
    }

    private static AuthorizationResult answer(ConvertibleClientHttpResponse response, String reference)
            throws IOException {
        var status = HttpStatus.resolve(response.getStatusCode().value());
        if (status == HttpStatus.CREATED) {
            var payment = response.bodyTo(PaymentBody.class);
            if (payment != null && payment.id() != null) {
                var known = PaymentStatus.fromOrchestrator(payment.status());
                if (known.isPresent()) {
                    return new Answered(payment.id(), known.get(), payment.statusReason());
                }
            }
            log.error("The orchestrator answered the payment of {} with a payment the store cannot read", reference);
            return new Unanswered("unreadable_answer");
        }
        if (status == HttpStatus.CONFLICT) {
            // The same key is still being processed: its answer comes with a later try.
            return new Unanswered("key_in_use");
        }
        if (status == HttpStatus.UNAUTHORIZED || status == HttpStatus.FORBIDDEN) {
            log.error("The orchestrator rejected the store's API key (check ORCHESTRATOR_API_KEY)");
            return new Unanswered("api_key_rejected");
        }
        var code = response.getStatusCode().value();
        if (response.getStatusCode().is5xxServerError() || code == HttpStatus.TOO_MANY_REQUESTS.value()) {
            log.warn("The orchestrator answered {} for the payment of {}", code, reference);
        } else {
            // A request the orchestrator refuses (400, 422) is the store's bug: trying again will not help.
            log.error("The orchestrator refused the payment of {} with {}", reference, code);
        }
        return new Unanswered("orchestrator_" + code);
    }

    /** {@code POST /api/v1/payments}: money in minor units, as the orchestrator takes it. */
    record CreatePayment(long amount, String currency, String paymentMethodToken, String reference) {}

    /** The fields of the orchestrator's payment that the store reads. */
    record PaymentBody(UUID id, String status, String statusReason) {}
}
