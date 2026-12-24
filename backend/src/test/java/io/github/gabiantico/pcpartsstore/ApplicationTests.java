package io.github.gabiantico.pcpartsstore;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** What every deploy depends on (D-013). */
@IntegrationTest
class ApplicationTests {

    @Autowired
    private Api api;

    @Test
    void the_api_is_ready_once_it_reaches_the_database() {
        var liveness = api.get("/actuator/health/liveness");
        var readiness = api.get("/actuator/health/readiness");

        assertThat(liveness.status()).isEqualTo(200);
        assertThat(readiness.status()).isEqualTo(200);
        assertThat(readiness.<String>json("$.status")).isEqualTo("UP");
    }

    @Test
    void an_unknown_path_is_a_problem_detail() {
        var response = api.get("/api/v1/no-such-thing");

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.contentType()).startsWith("application/problem+json");
        assertThat(response.<Integer>json("$.status")).isEqualTo(404);
    }

    @Test
    void the_api_describes_itself_with_openapi() {
        var docs = api.get("/v3/api-docs");

        assertThat(docs.status()).isEqualTo(200);
        assertThat(docs.<String>json("$.info.title")).isEqualTo("PC Parts Store API");
    }

    @Test
    void only_health_and_info_are_exposed() {
        assertThat(api.get("/actuator/env").status()).isEqualTo(404);
        assertThat(api.get("/actuator/beans").status()).isEqualTo(404);
    }
}
