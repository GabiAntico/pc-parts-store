package io.github.gabiantico.pcpartsstore.shared.application;

import java.time.Duration;

/**
 * Too many requests from the same client. The API answers {@code 429} with the stable {@link #code()} and a
 * {@code Retry-After} header.
 */
public abstract class TooManyRequestsException extends RuntimeException {

    private final String code;
    private final Duration retryAfter;

    protected TooManyRequestsException(String code, String message, Duration retryAfter) {
        super(message);
        this.code = code;
        this.retryAfter = retryAfter;
    }

    public String code() {
        return code;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
