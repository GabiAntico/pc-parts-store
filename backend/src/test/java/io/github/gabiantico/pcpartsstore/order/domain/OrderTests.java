package io.github.gabiantico.pcpartsstore.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import io.github.gabiantico.pcpartsstore.order.domain.Order.ProductQuantity;
import io.github.gabiantico.pcpartsstore.payment.domain.PaymentStatus;
import io.github.gabiantico.pcpartsstore.shared.domain.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderTests {

    private static final Instant NOW = Instant.parse("2026-12-24T12:00:00Z");
    private static final UUID ID = UUID.fromString("0b6f5c1e-8c1f-4f57-9d1a-3a7e2c9b1d10");
    private static final Customer CUSTOMER = new Customer("Ada Lovelace", "ada@example.com");
    private static final ShippingAddress ADDRESS =
            new ShippingAddress("Av. Colón 1234", " ", "Córdoba", "Córdoba", "X5000ABC");
    private static final OrderLine CPU =
            new OrderLine(UUID.randomUUID(), "cpu", "Ryzen 7 9800X3D", "AMD", new Money(89_999_900, "ARS"), 2);
    private static final OrderLine SSD =
            new OrderLine(UUID.randomUUID(), "ssd", "NV3 1 TB", "Kingston", new Money(8_999_900, "ARS"), 1);

    private static Order order() {
        return Order.place(ID, 1042, CUSTOMER, ADDRESS, List.of(CPU, SSD), "tok_approved", NOW);
    }

    @Test
    void a_new_order_awaits_its_payment_and_adds_up_its_lines() {
        var order = order();

        assertThat(order.status()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        assertThat(order.total()).isEqualTo(new Money(188_999_700, "ARS"));
        assertThat(order.paymentId()).isEmpty();
        assertThat(order.shippingAddress().line2()).isNull();
    }

    @Test
    void its_payment_is_named_by_the_order_and_keyed_by_it() {
        assertThat(order().reference()).isEqualTo("PCPS-001042");
        assertThat(order().idempotencyKey()).isEqualTo("order-0b6f5c1e-8c1f-4f57-9d1a-3a7e2c9b1d10");
    }

    @Test
    void an_order_has_at_least_one_line() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Order.place(ID, 1, CUSTOMER, ADDRESS, List.of(), "tok_approved", NOW));
    }

    @ParameterizedTest
    @CsvSource({"AUTHORIZED, PAID", "DECLINED, PAYMENT_FAILED", "FAILED, PAYMENT_FAILED", "UNKNOWN, PAYMENT_PENDING"})
    void the_first_answer_about_its_payment_sets_its_status(PaymentStatus payment, OrderStatus expected) {
        var order = order();
        var paymentId = UUID.randomUUID();

        assertThat(order.paymentAnswered(paymentId, payment, "a_reason", 0, NOW.plusSeconds(1)))
                .isTrue();

        assertThat(order.status()).isEqualTo(expected);
        assertThat(order.paymentId()).contains(paymentId);
        assertThat(order.paymentStatus()).contains(payment);
        assertThat(order.paymentStatusReason()).contains("a_reason");
        assertThat(order.updatedAt()).isEqualTo(NOW.plusSeconds(1));
    }

    @Test
    void an_unknown_payment_resolved_later_moves_the_order_forward() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.UNKNOWN, "processor_timeout", 0, NOW);

        assertThat(order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW.plusSeconds(60)))
                .isTrue();
        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
        assertThat(order.paymentStatusReason()).isEmpty();
    }

    @Test
    void an_order_never_moves_back() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW);

        // An older answer arriving late, and one the order already has.
        assertThat(order.paymentAnswered(paymentId, PaymentStatus.UNKNOWN, "processor_timeout", 0, NOW.plusSeconds(1)))
                .isFalse();
        assertThat(order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW.plusSeconds(2)))
                .isFalse();
        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
        assertThat(order.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void a_failed_payment_is_final() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.DECLINED, "insufficient_funds", 0, NOW);

        assertThat(order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW))
                .isFalse();
        assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    }

    // News of a step in between may come late, or never: the orchestrator's payment is the truth (D-021).
    @ParameterizedTest
    @CsvSource({"CAPTURED, SHIPPED", "VOIDED, CANCELLED", "EXPIRED, CANCELLED", "REFUNDED, REFUNDED"})
    void an_order_catches_up_with_its_payment_past_steps_it_did_not_hear_of(
            PaymentStatus payment, OrderStatus expected) {
        var order = order();
        var paymentId = UUID.randomUUID();

        assertThat(order.paymentAnswered(paymentId, payment, null, 0, NOW)).isTrue();
        assertThat(order.status()).isEqualTo(expected);
        assertThat(order.paymentId()).contains(paymentId);
    }

    @ParameterizedTest
    @CsvSource({"CAPTURED, SHIPPED", "VOIDED, CANCELLED", "EXPIRED, CANCELLED"})
    void a_paid_order_moves_on_with_its_payment(PaymentStatus payment, OrderStatus expected) {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW);

        assertThat(order.paymentAnswered(paymentId, payment, null, 0, NOW.plusSeconds(1)))
                .isTrue();
        assertThat(order.status()).isEqualTo(expected);
    }

    @Test
    void a_payment_still_being_created_changes_nothing() {
        var order = order();

        assertThat(order.paymentAnswered(UUID.randomUUID(), PaymentStatus.PENDING, null, 0, NOW))
                .isFalse();
        assertThat(order.status()).isEqualTo(OrderStatus.AWAITING_PAYMENT);
        assertThat(order.paymentId()).isEmpty();
    }

    @Test
    void an_order_whose_payment_was_refused_failed_with_no_payment() {
        var order = order();

        assertThat(order.paymentRefused("orchestrator_400", NOW.plusSeconds(1))).isTrue();

        assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(order.paymentId()).isEmpty();
        assertThat(order.paymentStatus()).isEmpty();
        assertThat(order.paymentStatusReason()).contains("orchestrator_400");
        assertThat(order.updatedAt()).isEqualTo(NOW.plusSeconds(1));
    }

    @Test
    void an_order_with_a_payment_is_never_refused() {
        var order = order();
        order.paymentAnswered(UUID.randomUUID(), PaymentStatus.UNKNOWN, "processor_timeout", 0, NOW);

        assertThat(order.paymentRefused("orchestrator_400", NOW)).isFalse();
        assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    @Test
    void an_order_has_one_payment() {
        var order = order();
        order.paymentAnswered(UUID.randomUUID(), PaymentStatus.UNKNOWN, null, 0, NOW);

        assertThatIllegalStateException()
                .isThrownBy(() -> order.paymentAnswered(UUID.randomUUID(), PaymentStatus.AUTHORIZED, null, 0, NOW));
    }

    @Test
    void an_event_moves_the_order_and_is_remembered_by_its_number() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.UNKNOWN, "processor_timeout", 0, NOW);

        assertThat(order.paymentEvent(paymentId, PaymentStatus.AUTHORIZED, null, 0, 2, NOW))
                .isEqualTo(PaymentEventOutcome.APPLIED);
        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
        assertThat(order.paymentEventNumber()).isEqualTo(2);

        // The unknown one, #1, arriving late; then #2 again.
        assertThat(order.paymentEvent(paymentId, PaymentStatus.UNKNOWN, "processor_timeout", 0, 1, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
        assertThat(order.paymentEvent(paymentId, PaymentStatus.AUTHORIZED, null, 0, 2, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void an_event_the_order_already_learned_from_the_checkout_is_old_news() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW);

        assertThat(order.paymentEvent(paymentId, PaymentStatus.AUTHORIZED, null, 0, 1, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
        assertThat(order.paymentEventNumber()).isEqualTo(1);
        // An unknown status the checkout never saw, older than authorized.
        assertThat(order.paymentEvent(paymentId, PaymentStatus.UNKNOWN, null, 0, 2, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
    }

    @Test
    void an_event_ahead_of_one_that_has_not_arrived_moves_the_order_there() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.UNKNOWN, null, 0, NOW);

        // #3, captured, before #2, authorized.
        assertThat(order.paymentEvent(paymentId, PaymentStatus.CAPTURED, null, 0, 3, NOW))
                .isEqualTo(PaymentEventOutcome.APPLIED);
        assertThat(order.paymentEvent(paymentId, PaymentStatus.AUTHORIZED, null, 0, 2, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
        assertThat(order.status()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void an_event_the_order_can_neither_follow_nor_has_passed_is_a_conflict() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.DECLINED, "insufficient_funds", 0, NOW);

        assertThat(order.paymentEvent(paymentId, PaymentStatus.AUTHORIZED, null, 0, 2, NOW))
                .isEqualTo(PaymentEventOutcome.CONFLICT);
        assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(order.paymentEventNumber()).isZero();
    }

    @Test
    void refunds_add_up_until_nothing_is_left() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.AUTHORIZED, null, 0, NOW);
        assertThat(order.refundable()).isEqualTo(Money.zero("ARS"));
        order.paymentAnswered(paymentId, PaymentStatus.CAPTURED, null, 0, NOW);
        assertThat(order.refundable()).isEqualTo(order.total());

        assertThat(order.paymentAnswered(paymentId, PaymentStatus.PARTIALLY_REFUNDED, null, 700, NOW))
                .isTrue();
        assertThat(order.paymentAnswered(paymentId, PaymentStatus.PARTIALLY_REFUNDED, null, 1_700, NOW))
                .isTrue();
        assertThat(order.status()).isEqualTo(OrderStatus.PARTIALLY_REFUNDED);
        assertThat(order.refunded()).isEqualTo(new Money(1_700, "ARS"));
        assertThat(order.refundable()).isEqualTo(new Money(188_998_000, "ARS"));

        assertThat(order.paymentAnswered(paymentId, PaymentStatus.REFUNDED, null, 188_999_700, NOW))
                .isTrue();
        assertThat(order.refunded()).isEqualTo(order.total());
        assertThat(order.refundable()).isEqualTo(Money.zero("ARS"));
    }

    @Test
    void a_refund_already_counted_is_not_counted_again() {
        var order = order();
        var paymentId = UUID.randomUUID();
        order.paymentAnswered(paymentId, PaymentStatus.PARTIALLY_REFUNDED, null, 1_700, NOW);

        // The events of the two refunds behind it, arriving after the back office's answer.
        assertThat(order.paymentEvent(paymentId, PaymentStatus.PARTIALLY_REFUNDED, null, 700, 3, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
        assertThat(order.paymentEvent(paymentId, PaymentStatus.PARTIALLY_REFUNDED, null, 1_700, 4, NOW))
                .isEqualTo(PaymentEventOutcome.ALREADY_KNOWN);
        assertThat(order.refunded()).isEqualTo(new Money(1_700, "ARS"));
    }

    @Test
    void knows_whether_a_request_is_the_one_it_was_placed_with() {
        var order = order();
        var lines = List.of(new ProductQuantity("cpu", 2), new ProductQuantity("ssd", 1));

        assertThat(order.placedWith(lines, CUSTOMER, ADDRESS, "tok_approved")).isTrue();
        assertThat(order.placedWith(List.of(new ProductQuantity("cpu", 2)), CUSTOMER, ADDRESS, "tok_approved"))
                .isFalse();
        assertThat(order.placedWith(lines, new Customer("Ada", "ada@example.com"), ADDRESS, "tok_approved"))
                .isFalse();
        assertThat(order.placedWith(lines, CUSTOMER, ADDRESS, "tok_declined_card_blocked"))
                .isFalse();
    }
}
