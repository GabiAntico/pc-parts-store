package io.github.gabiantico.pcpartsstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.github.gabiantico.pcpartsstore.order.application.CheckoutService;
import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator.Delivery;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator.Payment;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** The orchestrator's webhooks, signed as it signs them, and the job that asks again (D-021). */
@IntegrationTest
class PaymentWebhookTests {

    private static final String RYZEN = "amd-ryzen-7-9800x3d";
    private static final String WEBHOOKS = "/api/v1/webhooks/payments";

    @Autowired
    private Api api;

    @Autowired
    private FakeOrchestrator orchestrator;

    @Autowired
    private CheckoutService checkout;

    @Autowired
    private JdbcTemplate jdbc;

    private Map<String, Integer> seededStock;

    @BeforeEach
    void rememberTheStock() {
        orchestrator.reset();
        seededStock = Map.copyOf(jdbc.query("select slug, stock from products", rows -> {
            var stock = new HashMap<String, Integer>();
            while (rows.next()) {
                stock.put(rows.getString("slug"), rows.getInt("stock"));
            }
            return stock;
        }));
    }

    @AfterEach
    void putTheStockBack() {
        jdbc.update("delete from received_payment_events");
        jdbc.update("delete from order_lines");
        jdbc.update("delete from orders");
        seededStock.forEach((slug, stock) -> jdbc.update("update products set stock = ? where slug = ?", stock, slug));
    }

    private int stock() {
        return jdbc.queryForObject("select stock from products where slug = ?", Integer.class, RYZEN);
    }

    /** Places an order for one Ryzen with a test card, and returns its id. */
    private UUID place(String testCard) {
        var id = UUID.randomUUID();
        var body = """
                {"customer": {"name": "Ada Lovelace", "email": "ada@example.com"},
                 "shippingAddress": {"line1": "Av. Colón 1234", "city": "Córdoba", "province": "Córdoba",
                                     "postalCode": "5000"},
                 "lines": [{"product": "%s", "quantity": 1}],
                 "testCard": "%s"}
                """.formatted(RYZEN, testCard);
        assertThat(api.put("/api/v1/orders/" + id, body).status()).isEqualTo(201);
        return id;
    }

    private Payment paymentOf(UUID order) {
        return orchestrator.paymentFor("order-" + order);
    }

    private Api.Response deliver(Delivery delivery) {
        return api.post(WEBHOOKS, delivery.body(), delivery.headers());
    }

    private Api.Response deliver(Payment payment, String status, String reason, int number) {
        return deliver(FakeOrchestrator.delivery(payment, status, reason, number, Instant.now()));
    }

    private String status(UUID order) {
        return api.get("/api/v1/orders/" + order).json("$.status");
    }

    @Test
    void an_unknown_payment_authorized_later_pays_the_order() {
        var order = place("timeout");
        var payment = paymentOf(order);
        orchestrator.settle(payment, "Authorized", null);

        var response = deliver(payment, "Authorized", null, 2);

        assertThat(response.status()).isEqualTo(204);
        assertThat(status(order)).isEqualTo("paid");
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @Test
    void an_unknown_payment_declined_later_fails_the_order_and_puts_the_stock_back() {
        var order = place("timeout");

        deliver(paymentOf(order), "Declined", "processor_declined", 2);

        var read = api.get("/api/v1/orders/" + order);
        assertThat(read.<String>json("$.status")).isEqualTo("payment_failed");
        assertThat(read.<String>json("$.payment.reason")).isEqualTo("processor_declined");
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN));
    }

    @Test
    void the_same_event_twice_is_applied_once() {
        var order = place("timeout");
        var delivery = FakeOrchestrator.delivery(paymentOf(order), "Declined", null, 2, Instant.now());

        assertThat(deliver(delivery).status()).isEqualTo(204);
        assertThat(deliver(delivery).status()).isEqualTo(204);

        // Applied once: the stock went back once.
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN));
        assertThat(jdbc.queryForObject("select count(*) from received_payment_events", Integer.class))
                .isOne();
    }

    @Test
    void an_old_event_arriving_late_changes_nothing() {
        var order = place("timeout");
        var payment = paymentOf(order);
        deliver(payment, "Authorized", null, 2);

        assertThat(deliver(payment, "Unknown", "processor_timeout", 1).status()).isEqualTo(204);

        assertThat(status(order)).isEqualTo("paid");
    }

    @Test
    void a_cancelled_paid_order_gives_its_stock_back() {
        var order = place("approved");

        deliver(paymentOf(order), "Voided", null, 2);

        assertThat(status(order)).isEqualTo("cancelled");
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN));
    }

    @Test
    void an_order_that_never_heard_from_the_orchestrator_is_found_by_its_number() {
        orchestrator.answerWith(503);
        var order = place("approved");
        orchestrator.reset();
        var number = api.get("/api/v1/orders/" + order).<String>json("$.number");
        // The orchestrator did create it, but its answer was lost.
        var payment = new Payment(number, 89_999_900, "ARS", "Authorized", null);

        deliver(payment, "Authorized", null, 1);

        var read = api.get("/api/v1/orders/" + order);
        assertThat(read.<String>json("$.status")).isEqualTo("paid");
        assertThat(read.<String>json("$.payment.status")).isEqualTo("authorized");
    }

    @Test
    void an_event_for_another_amount_or_no_order_is_kept_but_changes_nothing() {
        orchestrator.answerWith(503);
        var order = place("approved");
        orchestrator.reset();
        var number = api.get("/api/v1/orders/" + order).<String>json("$.number");

        assertThat(deliver(new Payment(number, 100, "ARS", "Authorized", null), "Authorized", null, 1)
                        .status())
                .isEqualTo(204);
        assertThat(deliver(new Payment("PCPS-999999", 100, "ARS", "Authorized", null), "Authorized", null, 1)
                        .status())
                .isEqualTo(204);
        assertThat(deliver(new Payment(null, 100, "ARS", "Authorized", null), "Authorized", null, 1)
                        .status())
                .isEqualTo(204);

        assertThat(status(order)).isEqualTo("awaiting_payment");
        assertThat(jdbc.queryForList("select outcome from received_payment_events", String.class))
                .containsOnly("not_ours");
    }

    @Test
    void an_event_the_order_contradicts_makes_the_store_ask_the_orchestrator() {
        var order = place("insufficient-funds");
        var payment = paymentOf(order);
        orchestrator.reset();
        // The orchestrator still says declined: the event was wrong, the order stays as it is.
        orchestrator.settle(payment, "Declined", "insufficient_funds");
        orchestrator.keep(payment);

        assertThat(deliver(payment, "Authorized", null, 2).status()).isEqualTo(204);

        assertThat(status(order)).isEqualTo("payment_failed");
        assertThat(orchestrator.received()).hasSize(1);
        assertThat(jdbc.queryForObject("select outcome from received_payment_events", String.class))
                .isEqualTo("asked");
    }

    @Test
    void events_of_one_order_delivered_at_the_same_time_are_all_taken() throws Exception {
        // The orchestrator sends in parallel whatever is due, such as an order's whole story after an outage.
        for (var round = 0; round < 5; round++) {
            var id = place("approved");
            var payment = paymentOf(id);
            List<Callable<Api.Response>> deliveries = List.of(
                    () -> deliver(payment, "Authorized", null, 1),
                    () -> deliver(payment, "Captured", null, 2),
                    () -> deliver(payment, "PartiallyRefunded", null, 3),
                    () -> deliver(payment, "Refunded", null, 4));
            try (var threads = Executors.newFixedThreadPool(deliveries.size())) {
                for (var answer : threads.invokeAll(deliveries)) {
                    assertThat(answer.get().status()).isEqualTo(204);
                }
            }
            assertThat(status(id)).isEqualTo("refunded");
        }
    }

    @Test
    void a_payment_its_order_cannot_follow_is_kept_as_a_conflict_for_a_person() {
        var order = place("insufficient-funds");
        var payment = paymentOf(order);
        // The orchestrator says authorized: money held for an order that failed.
        orchestrator.settle(payment, "Authorized", null);

        assertThat(deliver(payment, "Authorized", null, 2).status()).isEqualTo(204);

        assertThat(status(order)).isEqualTo("payment_failed");
        assertThat(jdbc.queryForObject("select outcome from received_payment_events", String.class))
                .isEqualTo("conflict");
    }

    @Test
    void a_conflict_the_orchestrator_cannot_be_asked_about_is_delivered_again() {
        var order = place("insufficient-funds");
        var payment = paymentOf(order);
        var delivery = FakeOrchestrator.delivery(payment, "Authorized", null, 2, Instant.now());
        orchestrator.answerWith(503);

        var refused = deliver(delivery);

        assertThat(refused.status()).isEqualTo(503);
        assertThat(refused.<String>json("$.code")).isEqualTo("webhook.try_later");
        assertThat(jdbc.queryForObject("select count(*) from received_payment_events", Integer.class))
                .isZero();

        // Delivered again, once the orchestrator answers: still declined.
        orchestrator.reset();
        orchestrator.keep(payment);
        assertThat(deliver(delivery).status()).isEqualTo(204);
        assertThat(jdbc.queryForObject("select outcome from received_payment_events", String.class))
                .isEqualTo("asked");
    }

    @Test
    void a_delivery_not_signed_by_the_orchestrator_is_refused() {
        var order = place("timeout");
        var delivery = FakeOrchestrator.delivery(paymentOf(order), "Authorized", null, 2, Instant.now());
        var forged = Delivery.signed(
                delivery.id(),
                Long.parseLong(delivery.timestamp()),
                delivery.body(),
                "whsec_AgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgI=");

        assertThat(deliver(forged).<String>json("$.code")).isEqualTo("webhook.invalid_signature");
        assertThat(deliver(forged).status()).isEqualTo(401);
        assertThat(deliver(delivery.withBody(delivery.body().replace("Authorized", "Captured")))
                        .status())
                .isEqualTo(401);
        assertThat(api.post(WEBHOOKS, delivery.body(), Map.of()).status()).isEqualTo(401);
        assertThat(status(order)).isEqualTo("payment_pending");
    }

    @Test
    void a_delivery_signed_more_than_five_minutes_ago_is_refused() {
        var order = place("timeout");
        var old = FakeOrchestrator.delivery(
                paymentOf(order), "Authorized", null, 2, Instant.now().minusSeconds(301));

        assertThat(deliver(old).status()).isEqualTo(401);
        assertThat(status(order)).isEqualTo("payment_pending");
    }

    // Signed by the orchestrator, but not an event the store can keep: a final 400, never a 500 delivered again.
    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "\"paymentId\":\"PAYMENT\"|\"paymentId\":null",
                "\"currency\":\"ARS\"|\"currency\":null",
                "\"currency\":\"ARS\"|\"currency\":\"pesos\"",
                "\"amount\":AMOUNT,|\"amount\":-1,",
                "\"status\":\"Authorized\"|\"status\":\"Teleported\"",
                "\"type\":\"payment.authorized\"|\"type\":null",
                "\"type\":\"payment.authorized\"|\"type\":\"payment.authorized.and.then.some.more.words\"",
                "\"number\":2|\"number\":0",
                "\"data\":{|\"other\":{",
                "{\"id\":\"|{\"id\":\"not-a-uuid"
            })
    void a_signed_event_the_store_cannot_keep_is_a_final_400(String field, String broken) {
        var order = place("timeout");
        var payment = paymentOf(order);
        var event = FakeOrchestrator.delivery(payment, "Authorized", null, 2, Instant.now())
                .body()
                .replace(payment.id.toString(), "PAYMENT")
                .replace("\"amount\":" + payment.amount + ",", "\"amount\":AMOUNT,");
        assertThat(event).contains(field);
        var body = event.replace(field, broken)
                .replace("PAYMENT", payment.id.toString())
                .replace("AMOUNT", Long.toString(payment.amount));
        String id = JsonPath.read(event, "$.id");

        var response =
                deliver(Delivery.signed(id, Instant.now().getEpochSecond(), body, FakeOrchestrator.WEBHOOK_SECRET));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.<String>json("$.code")).isEqualTo("webhook.malformed");
        assertThat(status(order)).isEqualTo("payment_pending");
    }

    @Test
    void a_signed_body_that_is_not_an_event_is_a_400() {
        var unreadable = Delivery.signed(
                UUID.randomUUID().toString(), Instant.now().getEpochSecond(), "[1, 2", FakeOrchestrator.WEBHOOK_SECRET);

        assertThat(deliver(unreadable).status()).isEqualTo(400);
        assertThat(deliver(unreadable).<String>json("$.code")).isEqualTo("webhook.malformed");
    }

    @Test
    void the_job_asks_about_the_least_recently_asked_first_so_none_waits_forever() {
        orchestrator.answerWith(503);
        var first = place("approved");
        var second = place("approved");
        orchestrator.reset();
        // Still no answer: nothing about the orders changes, but each run goes on to the next one.
        orchestrator.answerWith(503);

        checkout.askAgain(Duration.ZERO, 1);
        checkout.askAgain(Duration.ZERO, 1);
        checkout.askAgain(Duration.ZERO, 1);

        assertThat(orchestrator.received())
                .extracting(FakeOrchestrator.Received::idempotencyKey)
                .containsExactly("order-" + first, "order-" + second, "order-" + first);
        assertThat(status(first)).isEqualTo("awaiting_payment");
    }

    @Test
    void the_job_completes_an_unanswered_payment_with_the_same_key() {
        orchestrator.answerWith(503);
        var order = place("approved");
        orchestrator.reset();

        // Not yet quiet for long enough: left alone.
        assertThat(checkout.askAgain(Duration.ofMinutes(1), 20)).isZero();
        assertThat(checkout.askAgain(Duration.ZERO, 20)).isOne();

        assertThat(status(order)).isEqualTo("paid");
        assertThat(orchestrator.received())
                .extracting(FakeOrchestrator.Received::idempotencyKey)
                .containsExactly("order-" + order);
    }

    @Test
    void the_job_goes_on_past_an_order_whose_key_now_has_another_payment() {
        var odd = place("timeout");
        var paymentOfOdd = paymentOf(odd);
        // As if the store had signed up again: the same key, a new payment.
        orchestrator.reset();
        orchestrator.answerWith(503);
        var waiting = place("approved");
        orchestrator.reset();

        assertThat(checkout.askAgain(Duration.ZERO, 20)).isEqualTo(2);

        assertThat(status(odd)).isEqualTo("payment_pending");
        assertThat(api.get("/api/v1/orders/" + odd).<String>json("$.payment.status"))
                .isEqualTo("unknown");
        assertThat(paymentOf(odd).id).isNotEqualTo(paymentOfOdd.id);
        assertThat(status(waiting)).isEqualTo("paid");
    }

    @Test
    void the_job_finds_out_how_an_unknown_payment_ended_and_leaves_settled_ones_alone() {
        var pending = place("timeout");
        var paid = place("approved");
        orchestrator.settle(paymentOf(pending), "Authorized", null);
        var before = orchestrator.received().size();

        checkout.askAgain(Duration.ZERO, 20);

        assertThat(status(pending)).isEqualTo("paid");
        assertThat(status(paid)).isEqualTo("paid");
        assertThat(orchestrator.received()).hasSize(before + 1);
    }
}
