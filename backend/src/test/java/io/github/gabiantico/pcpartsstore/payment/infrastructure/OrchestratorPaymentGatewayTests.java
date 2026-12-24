package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationRequest;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Answered;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Refused;
import io.github.gabiantico.pcpartsstore.payment.application.AuthorizationResult.Unanswered;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.client.RestClient;

/** The HTTP client against a fake orchestrator over real HTTP. */
class OrchestratorPaymentGatewayTests {

    private static final FakeOrchestrator orchestrator = FakeOrchestrator.start();
    private static final AuthorizationRequest REQUEST =
            new AuthorizationRequest(new Money(98_999_800, "ARS"), "tok_approved", "PCPS-001042", "order-0b6f5c1e");

    private final OrchestratorPaymentGateway gateway = gateway(FakeOrchestrator.API_KEY);

    private static OrchestratorPaymentGateway gateway(String apiKey) {
        return new OrchestratorPaymentGateway(
                RestClient.builder(),
                new OrchestratorProperties(
                        URI.create(orchestrator.baseUrl()),
                        apiKey,
                        Duration.ofSeconds(1),
                        Duration.ofSeconds(1),
                        null));
    }

    @BeforeEach
    void reset() {
        orchestrator.reset();
    }

    @AfterAll
    static void stop() {
        orchestrator.close();
    }

    @Test
    void sends_the_payment_with_the_api_key_and_the_idempotency_key() {
        var result = gateway.authorize(REQUEST);

        assertThat(result).isInstanceOfSatisfying(Answered.class, answered -> {
            assertThat(answered.status()).isEqualTo(PaymentStatus.AUTHORIZED);
            assertThat(answered.statusReason()).isNull();
        });
        var sent = orchestrator.received().getFirst();
        assertThat(sent.apiKey()).isEqualTo(FakeOrchestrator.API_KEY);
        assertThat(sent.idempotencyKey()).isEqualTo("order-0b6f5c1e");
        assertThat(sent.<Integer>json("$.amount")).isEqualTo(98_999_800);
        assertThat(sent.<String>json("$.currency")).isEqualTo("ARS");
        assertThat(sent.<String>json("$.paymentMethodToken")).isEqualTo("tok_approved");
        assertThat(sent.<String>json("$.reference")).isEqualTo("PCPS-001042");
    }

    @Test
    void reads_a_declined_payment_with_its_reason() {
        var result = gateway.authorize(new AuthorizationRequest(
                REQUEST.amount(), "tok_declined_insufficient_funds", REQUEST.reference(), "another-key"));

        assertThat(result).isInstanceOfSatisfying(Answered.class, answered -> {
            assertThat(answered.status()).isEqualTo(PaymentStatus.DECLINED);
            assertThat(answered.statusReason()).isEqualTo("insufficient_funds");
        });
    }

    @Test
    void the_same_key_twice_is_the_same_payment() {
        var first = (Answered) gateway.authorize(REQUEST);
        var second = (Answered) gateway.authorize(REQUEST);

        assertThat(second.paymentId()).isEqualTo(first.paymentId());
        assertThat(orchestrator.paymentsCreated()).isEqualTo(1);
    }

    // A payment may exist, or a later try may get past it: the same key finds out.
    @ParameterizedTest
    @CsvSource({
        "409, key_in_use",
        "401, api_key_rejected",
        "403, api_key_rejected",
        "503, orchestrator_503",
        "500, orchestrator_500",
        "429, orchestrator_429",
        "408, orchestrator_408"
    })
    void an_answer_a_later_try_may_get_past_is_no_answer_to_rely_on(int status, String reason) {
        orchestrator.answerWith(status);

        assertThat(gateway.authorize(REQUEST)).isEqualTo(new Unanswered(reason));
    }

    // Refused before any payment was created, for a body every try of the order repeats.
    @ParameterizedTest
    @CsvSource({"400", "404", "422"})
    void a_request_the_orchestrator_refuses_has_no_payment(int status) {
        orchestrator.answerWith(status, "validation.failed");

        assertThat(gateway.authorize(REQUEST)).isEqualTo(new Refused("orchestrator_" + status));
    }

    @Test
    void a_key_used_for_another_payment_is_not_a_refusal_since_that_payment_exists() {
        orchestrator.answerWith(422, "idempotency.key_reused");

        assertThat(gateway.authorize(REQUEST)).isEqualTo(new Unanswered("key_reused"));
    }

    @Test
    void a_422_with_no_readable_problem_is_a_refusal() {
        orchestrator.answerWith(422);

        assertThat(gateway.authorize(REQUEST)).isEqualTo(new Refused("orchestrator_422"));
    }

    @Test
    void an_answer_that_comes_too_late_is_no_answer() {
        orchestrator.answerAfter(Duration.ofMillis(1500));

        assertThat(gateway.authorize(REQUEST)).isEqualTo(new Unanswered("no_answer"));
    }

    @Test
    void an_orchestrator_that_cannot_be_reached_is_no_answer() {
        var unreachable = new OrchestratorPaymentGateway(
                RestClient.builder(),
                new OrchestratorProperties(
                        URI.create("http://127.0.0.1:9"), "key", Duration.ofSeconds(1), Duration.ofSeconds(1), null));

        assertThat(unreachable.authorize(REQUEST)).isEqualTo(new Unanswered("no_answer"));
    }

    @Test
    void without_an_api_key_it_is_not_configured_and_sends_none() {
        assertThat(gateway.isConfigured()).isTrue();
        assertThat(gateway(" ").isConfigured()).isFalse();
        assertThat(gateway(null).isConfigured()).isFalse();

        gateway(null).authorize(REQUEST);
        assertThat(orchestrator.received().getFirst().apiKey()).isNull();
    }

    @Test
    void its_settings_never_show_the_api_key() {
        var properties = new OrchestratorProperties(
                URI.create("http://orchestrator"), "a-key", Duration.ofSeconds(1), Duration.ofSeconds(1), null);

        assertThat(properties.toString()).doesNotContain("a-key").contains("(set)");
    }
}
