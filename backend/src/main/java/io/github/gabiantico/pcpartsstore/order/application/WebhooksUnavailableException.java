package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.UnavailableException;

/** The event cannot be applied now; the orchestrator delivers it again later (D-021). */
public final class WebhooksUnavailableException extends UnavailableException {

    public static final String NOT_CONFIGURED = "webhook.not_configured";
    public static final String TRY_LATER = "webhook.try_later";

    WebhooksUnavailableException(String code, String message) {
        super(code, message);
    }

    public static WebhooksUnavailableException notConfigured() {
        return new WebhooksUnavailableException(NOT_CONFIGURED, "The store has no secret to check webhooks with.");
    }

    static WebhooksUnavailableException tryLater(String why) {
        return new WebhooksUnavailableException(TRY_LATER, why);
    }
}
