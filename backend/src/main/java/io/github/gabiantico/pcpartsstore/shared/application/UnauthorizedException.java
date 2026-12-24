package io.github.gabiantico.pcpartsstore.shared.application;

/** A request that does not prove who sent it. The API answers {@code 401} with the stable {@link #code()}. */
public abstract class UnauthorizedException extends RuntimeException {

    private final String code;

    protected UnauthorizedException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
