package io.github.gabiantico.pcpartsstore.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/** Points the store at a {@link FakeOrchestrator}, with a short read timeout so a slow answer is quick to test. */
@TestConfiguration(proxyBeanMethods = false)
public class FakeOrchestratorConfiguration {

    /** How long the store waits for the fake. */
    public static final String READ_TIMEOUT = "2s";

    /** Not a real key, and does not look like one. */
    public static final String MERCADO_PAGO_PUBLIC_KEY = "test-public-key";

    @Bean(destroyMethod = "close")
    FakeOrchestrator fakeOrchestrator() {
        return FakeOrchestrator.start();
    }

    @Bean
    DynamicPropertyRegistrar orchestratorProperties(FakeOrchestrator orchestrator) {
        return registry -> {
            registry.add("store.orchestrator.base-url", orchestrator::baseUrl);
            registry.add("store.orchestrator.api-key", () -> FakeOrchestrator.API_KEY);
            registry.add("store.orchestrator.read-timeout", () -> READ_TIMEOUT);
            registry.add("store.orchestrator.webhook-secret", () -> FakeOrchestrator.WEBHOOK_SECRET);
            registry.add("store.mercado-pago.public-key", () -> MERCADO_PAGO_PUBLIC_KEY);
            registry.add("store.admin.password", () -> BackOffice.PASSWORD);
            // The tests run it themselves: a schedule would change orders under them.
            registry.add("store.payments.ask-again.enabled", () -> "false");
        };
    }
}
