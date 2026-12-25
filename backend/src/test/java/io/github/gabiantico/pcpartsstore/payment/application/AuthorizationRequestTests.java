package io.github.gabiantico.pcpartsstore.payment.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import org.junit.jupiter.api.Test;

class AuthorizationRequestTests {

    @Test
    void the_card_and_the_orders_id_stay_out_of_the_logs() {
        var request = new AuthorizationRequest(new Money(100, "ARS"), "mp:visa:card-token", "PCPS-001001", "order-id");

        assertThat(request.toString())
                .contains("PCPS-001001")
                .doesNotContain("card-token")
                .doesNotContain("order-id");
    }
}
