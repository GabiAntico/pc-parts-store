package io.github.gabiantico.pcpartsstore.shared.application;

/**
 * A request that is well formed but breaks a rule of the store. The API answers {@code 400} with the stable
 * {@link #code()}.
 */
public abstract class InvalidRequestException extends RuntimeException {

    private final String code;

    protected InvalidRequestException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
