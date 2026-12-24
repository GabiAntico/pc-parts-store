package io.github.gabiantico.pcpartsstore.shared.application;

/**
 * A request that conflicts with the current state of the store, such as a cart whose stock changed. The API answers {@code 409} with the stable {@link #code()}.
 */
public abstract class ConflictException extends RuntimeException {

    private final String code;

    protected ConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
