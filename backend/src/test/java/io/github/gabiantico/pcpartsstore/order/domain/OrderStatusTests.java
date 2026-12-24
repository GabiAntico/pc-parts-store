package io.github.gabiantico.pcpartsstore.order.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderStatusTests {

    @ParameterizedTest
    @CsvSource({
        "AWAITING_PAYMENT, PAID, true",
        "AWAITING_PAYMENT, SHIPPED, true",
        "PAYMENT_PENDING, CANCELLED, true",
        "PAID, REFUNDED, true",
        "PARTIALLY_REFUNDED, REFUNDED, true",
        "PAID, PAID, false",
        "PAID, PAYMENT_PENDING, false",
        "PAYMENT_FAILED, PAID, false",
        "CANCELLED, SHIPPED, false",
        "REFUNDED, PARTIALLY_REFUNDED, false"
    })
    void an_order_only_reaches_statuses_ahead_of_it(OrderStatus from, OrderStatus to, boolean reaches) {
        assertThat(from.canReach(to)).isEqualTo(reaches);
    }
}
