package io.github.gabiantico.pcpartsstore.shared.application;

/**
 * A request that cannot be served right now, such as a payment while payments are not set up. The API answers {@code 503} with the stable {@link #code()}.
 */
public abstract class UnavailableException extends RuntimeException {

    private final String code;

    protected UnavailableException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
