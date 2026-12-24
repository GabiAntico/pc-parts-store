package io.github.gabiantico.pcpartsstore.shared.application;

/** Something a request names does not exist. The API answers {@code 404} with the stable {@link #code()}. */
public abstract class NotFoundException extends RuntimeException {

    private final String code;

    protected NotFoundException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
