package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.InvalidRequestException;

public final class UnknownTestCardException extends InvalidRequestException {

    public static final String CODE = "checkout.unknown_test_card";

    public UnknownTestCardException() {
        super(CODE, "There is no such test card.");
    }
}
