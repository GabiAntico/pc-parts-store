package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.gabiantico.pcpartsstore.payment.application.WebhookVerifier.Verification;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StandardWebhookVerifierTests {

    // The Standard Webhooks specification's example, also in the orchestrator's tests.
    private static final String SECRET = "whsec_MfKQ9r8GKYqrTwjUPD8ILPZIo2LaLaSw";
    private static final String ID = "msg_p5jXN8AQM9LWM0D4loKWxJek";
    private static final String TIMESTAMP = "1614265330";
    private static final String BODY = "{\"test\": 2432232314}";
    private static final String SIGNATURE = "v1,g0hM9SsE+OTPJTGt/tmIKtSyZlE3uFJELVlNIOLJ1OE=";

    private static StandardWebhookVerifier verifier(String secret, Instant now) {
        return new StandardWebhookVerifier(
                new OrchestratorProperties(
                        URI.create("http://orchestrator"), "key", Duration.ofSeconds(1), Duration.ofSeconds(1), secret),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private final StandardWebhookVerifier verifier = verifier(SECRET, Instant.ofEpochSecond(1614265330 + 60));

    @Test
    void accepts_the_specifications_example() {
        assertThat(verifier.verify(ID, TIMESTAMP, SIGNATURE, BODY)).isEqualTo(Verification.VALID);
    }

    @Test
    void accepts_any_of_several_signatures_as_when_the_secret_is_being_rotated() {
        assertThat(verifier.verify(ID, TIMESTAMP, "v1,c2lnbmVkIHdpdGggYW4gb2xkIHNlY3JldA== " + SIGNATURE, BODY))
                .isEqualTo(Verification.VALID);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "v1,g0hM9SsE+OTPJTGt/tmIKtSyZlE3uFJELVlNIOLJ1OF=",
                "v2,g0hM9SsE+OTPJTGt/tmIKtSyZlE3uFJELVlNIOLJ1OE=",
                "g0hM9SsE+OTPJTGt/tmIKtSyZlE3uFJELVlNIOLJ1OE=",
                "v1,not base64!",
                ""
            })
    void refuses_a_signature_that_does_not_match(String signature) {
        assertThat(verifier.verify(ID, TIMESTAMP, signature, BODY)).isEqualTo(Verification.BAD_SIGNATURE);
    }

    @Test
    void refuses_a_body_or_an_id_changed_on_the_way() {
        assertThat(verifier.verify(ID, TIMESTAMP, SIGNATURE, "{\"test\": 2432232315}"))
                .isEqualTo(Verification.BAD_SIGNATURE);
        assertThat(verifier.verify("msg_other", TIMESTAMP, SIGNATURE, BODY)).isEqualTo(Verification.BAD_SIGNATURE);
    }

    @Test
    void refuses_a_delivery_more_than_five_minutes_away_from_now() {
        var sent = Instant.ofEpochSecond(1614265330);

        assertThat(verifier(SECRET, sent.plusSeconds(300)).verify(ID, TIMESTAMP, SIGNATURE, BODY))
                .isEqualTo(Verification.VALID);
        assertThat(verifier(SECRET, sent.plusSeconds(301)).verify(ID, TIMESTAMP, SIGNATURE, BODY))
                .isEqualTo(Verification.TOO_OLD);
        assertThat(verifier(SECRET, sent.minusSeconds(301)).verify(ID, TIMESTAMP, SIGNATURE, BODY))
                .isEqualTo(Verification.TOO_OLD);
    }

    @Test
    void refuses_missing_or_unreadable_headers() {
        assertThat(verifier.verify(null, TIMESTAMP, SIGNATURE, BODY)).isEqualTo(Verification.MALFORMED);
        assertThat(verifier.verify(ID, null, SIGNATURE, BODY)).isEqualTo(Verification.MALFORMED);
        assertThat(verifier.verify(ID, "yesterday", SIGNATURE, BODY)).isEqualTo(Verification.MALFORMED);
        assertThat(verifier.verify(ID, TIMESTAMP, null, BODY)).isEqualTo(Verification.MALFORMED);
    }

    @Test
    void is_not_configured_without_a_secret_and_refuses_one_that_is_not_a_webhook_secret() {
        assertThat(verifier(null, Instant.now()).isConfigured()).isFalse();
        assertThat(verifier(" ", Instant.now()).isConfigured()).isFalse();
        assertThat(verifier.isConfigured()).isTrue();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> verifier("MfKQ9r8GKYqrTwjUPD8ILPZIo2LaLaSw", Instant.now()));
    }
}
