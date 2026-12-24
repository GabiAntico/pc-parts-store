package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationRequest;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Answered;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Refused;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Unanswered;
import io.github.gabiantico.pcpartsstore.payment.application.PaymentGateway;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.Optional;
import java.util.Set;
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

    /** Answers that a later try may get past: a request timeout, too early, too many requests. */
    private static final Set<Integer> TRANSIENT = Set.of(408, 425, 429);

    private static final String KEY_REUSED = "idempotency.key_reused";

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

    @Override
    public AuthorizationResult payment(UUID paymentId) {
        try {
            return http.get().uri("/api/v1/payments/{id}", paymentId).exchange((sent, response) -> {
                if (response.getStatusCode().value() == 200) {
                    var payment = response.bodyTo(PaymentBody.class);
                    var known = payment == null
                            ? Optional.<PaymentStatus>empty()
                            : PaymentStatus.fromOrchestrator(payment.status());
                    if (known.isPresent() && paymentId.equals(payment.id())) {
                        return new Answered(payment.id(), known.get(), payment.statusReason());
                    }
                    return new Unanswered("unreadable_answer");
                }
                log.warn(
                        "The orchestrator answered {} for payment {}",
                        response.getStatusCode().value(),
                        paymentId);
                return new Unanswered("orchestrator_" + response.getStatusCode().value());
            });
        } catch (RestClientException exception) {
            log.warn("No answer from the orchestrator for payment {}: {}", paymentId, exception.getMessage());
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
            // Checked before the key is looked up, so it says nothing about a payment an earlier, unanswered try may
            // have created. The order waits: once the key is fixed, a try with the same key finds out.
            log.error("The orchestrator rejected the store's API key (check ORCHESTRATOR_API_KEY)");
            return new Unanswered("api_key_rejected");
        }
        var code = response.getStatusCode().value();
        if (!response.getStatusCode().is4xxClientError() || TRANSIENT.contains(code)) {
            log.warn("The orchestrator answered {} for the payment of {}", code, reference);
            return new Unanswered("orchestrator_" + code);
        }
        if (code == 422 && KEY_REUSED.equals(problemCode(response))) {
            // The key already has a payment, for another body: the store sent two bodies for one order, a bug. That
            // payment may hold money, so the order waits for a person instead of failing.
            log.error("The orchestrator has another payment for the key of {}", reference);
            return new Unanswered("key_reused");
        }
        // Any other refusal (400, 404, 422 for a broken rule) comes before a payment is created, for this body and so
        // for every try of this order, which always sends the same one: there is no payment, and none will be.
        log.error("The orchestrator refused the payment of {} with {}", reference, code);
        return new Refused("orchestrator_" + code);
    }

    /** The code of the orchestrator's problem answer, or null when it has none or cannot be read. */
    private static String problemCode(ConvertibleClientHttpResponse response) {
        try {
            var problem = response.bodyTo(ProblemBody.class);
            return problem == null ? null : problem.code();
        } catch (RestClientException exception) {
            return null;
        }
    }

    /** {@code POST /api/v1/payments}: money in minor units, as the orchestrator takes it. */
    record CreatePayment(long amount, String currency, String paymentMethodToken, String reference) {}

    /** The fields of the orchestrator's payment that the store reads. */
    record PaymentBody(UUID id, String status, String statusReason) {}

    /** The field of the orchestrator's problem answers that the store reads. */
    record ProblemBody(String code) {}
}
