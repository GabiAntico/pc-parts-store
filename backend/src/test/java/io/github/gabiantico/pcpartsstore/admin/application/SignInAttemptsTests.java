package io.github.gabiantico.pcpartsstore.admin.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class SignInAttemptsTests {

    private Instant now = Instant.parse("2026-12-26T12:00:00Z");

    private final SignInAttempts attempts = new SignInAttempts(new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });

    private void fail(String client, int times) {
        for (var attempt = 0; attempt < times; attempt++) {
            assertThat(attempts.begin(client)).isEmpty();
        }
    }

    @Test
    void the_wait_ends_with_the_window_that_began_with_the_first_failure() {
        fail("a", 1);
        now = now.plusSeconds(60);
        fail("a", 4);

        assertThat(attempts.begin("a")).contains(Duration.ofMinutes(4));
        // Trying meanwhile does not make it longer.
        now = now.plus(Duration.ofMinutes(4));
        fail("a", 5);
        assertThat(attempts.begin("a")).contains(SignInAttempts.WINDOW);
    }

    @Test
    void a_success_forgets_the_failures() {
        fail("a", 4);
        attempts.succeeded("a");

        fail("a", 5);
        assertThat(attempts.begin("a")).isPresent();
    }

    @Test
    void the_oldest_client_is_forgotten_when_there_are_too_many() {
        fail("first", 5);
        for (var client = 0; client < SignInAttempts.MAX_CLIENTS; client++) {
            attempts.begin("client-" + client);
        }

        assertThat(attempts.begin("first")).isEmpty();
    }
}
