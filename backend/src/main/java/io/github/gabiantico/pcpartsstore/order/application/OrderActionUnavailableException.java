package io.github.gabiantico.pcpartsstore.order.application;

import io.github.gabiantico.pcpartsstore.shared.application.UnavailableException;

/** The orchestrator did not confirm an action of the back office: it may be done or not, and trying again is safe. */
public final class OrderActionUnavailableException extends UnavailableException {

    OrderActionUnavailableException() {
        super(
                "order.payment_unavailable",
                "The payment service did not confirm it. Try again: it is never done twice.");
    }
}
