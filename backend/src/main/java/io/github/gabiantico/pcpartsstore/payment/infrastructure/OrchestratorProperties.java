package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Where the payment orchestrator is, and the store's API key there (D-011). Both come from the environment
 * ({@code ORCHESTRATOR_URL}, {@code ORCHESTRATOR_API_KEY}); the key is never logged.
 *
 * @param readTimeout how long to wait for an answer: longer than the orchestrator takes to fail over
 */
@ConfigurationProperties("store.orchestrator")
public record OrchestratorProperties(
        URI baseUrl,
        String apiKey,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("30s") Duration readTimeout) {

    boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Keeps the key out of logs and error messages. */
    @Override
    public String toString() {
        return "OrchestratorProperties[baseUrl=" + baseUrl + ", apiKey=" + (hasApiKey() ? "(set)" : "(none)")
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout + "]";
    }
}
