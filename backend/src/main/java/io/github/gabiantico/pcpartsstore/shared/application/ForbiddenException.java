package io.github.gabiantico.pcpartsstore.shared.application;

/** A request its sender may not make. The API answers {@code 403} with the stable {@link #code()}. */
public abstract class ForbiddenException extends RuntimeException {

    private final String code;

    protected ForbiddenException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
