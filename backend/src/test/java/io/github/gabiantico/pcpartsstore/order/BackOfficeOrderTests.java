package io.github.gabiantico.pcpartsstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.BackOffice;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator.Payment;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** What the admin does with orders, through the API and against the orchestrator's rules (D-023). */
@IntegrationTest
class BackOfficeOrderTests {

    private static final String RYZEN = "amd-ryzen-7-9800x3d";
    private static final String ORDERS = "/api/v1/admin/orders";
    private static final long TOTAL = 89_999_900;

    @Autowired
    private Api api;

    @Autowired
    private FakeOrchestrator orchestrator;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Map<String, Integer> seededStock;
    private BackOffice admin;

    @BeforeEach
    void signIn() {
        orchestrator.reset();
        seededStock = Map.copyOf(jdbc.query("select slug, stock from products", rows -> {
            var stock = new HashMap<String, Integer>();
            while (rows.next()) {
                stock.put(rows.getString("slug"), rows.getInt("stock"));
            }
            return stock;
        }));
        admin = BackOffice.signedIn(api);
    }

    @AfterEach
    void putTheStockBack() {
        orchestrator.reset();
        jdbc.update("delete from received_payment_events");
        jdbc.update("delete from order_lines");
        jdbc.update("delete from orders");
        seededStock.forEach((slug, stock) -> jdbc.update("update products set stock = ? where slug = ?", stock, slug));
    }

    private int stock() {
        return jdbc.queryForObject("select stock from products where slug = ?", Integer.class, RYZEN);
    }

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

    private UUID shipped() {
        var id = place("approved");
        assertThat(ship(id).status()).isEqualTo(200);
        return id;
    }

    private Payment paymentOf(UUID order) {
        return orchestrator.paymentFor("order-" + order);
    }

    private Api.Response ship(UUID order) {
        return admin.post(ORDERS + "/" + order + "/ship", null);
    }

    private Api.Response cancel(UUID order) {
        return admin.post(ORDERS + "/" + order + "/cancel", null);
    }

    private Api.Response refund(UUID order, UUID refund, long amount) {
        return admin.put(ORDERS + "/" + order + "/refunds/" + refund, "{\"amount\": %d}".formatted(amount));
    }

    private static String status(Api.Response response) {
        return response.json("$.order.status");
    }

    private static long amount(Api.Response response, String path) {
        return response.<Number>json(path).longValue();
    }

    private static String code(Api.Response response) {
        return response.json("$.code");
    }

    private void deliver(Payment payment, int number) {
        var delivery = FakeOrchestrator.delivery(payment, payment.status(), payment.reason(), number, Instant.now());
        assertThat(api.post("/api/v1/webhooks/payments", delivery.body(), delivery.headers())
                        .status())
                .isEqualTo(204);
    }

    // The list

    @Test
    void lists_the_orders_newest_first_a_page_at_a_time() {
        var first = place("approved");
        var second = place("insufficient-funds");
        var third = place("approved");

        var page = admin.get(ORDERS + "?size=2");
        var next = admin.get(ORDERS + "?size=2&page=1");

        assertThat(page.<List<String>>json("$.items[*].id")).containsExactly(third.toString(), second.toString());
        assertThat(page.<Integer>json("$.totalItems")).isEqualTo(3);
        assertThat(page.<Integer>json("$.totalPages")).isEqualTo(2);
        assertThat(next.<List<String>>json("$.items[*].id")).containsExactly(first.toString());
        assertThat(page.<String>json("$.items[1].status")).isEqualTo("payment_failed");
        assertThat(page.<String>json("$.items[1].customerName")).isEqualTo("Ada Lovelace");
        assertThat(page.<Integer>json("$.items[1].units")).isEqualTo(1);
        assertThat(amount(page, "$.items[1].total.amount")).isEqualTo(TOTAL);
        assertThat(page.header("Cache-Control")).contains("no-store");
    }

    @Test
    void lists_the_orders_in_one_status() {
        place("approved");
        var failed = place("insufficient-funds");

        var page = admin.get(ORDERS + "?status=payment_failed");

        assertThat(page.<List<String>>json("$.items[*].id")).containsExactly(failed.toString());
        assertThat(page.<Integer>json("$.totalItems")).isEqualTo(1);
    }

    @Test
    void reads_a_page_in_a_few_queries_however_many_orders_it_has() {
        for (var order = 0; order < 4; order++) {
            place("approved");
        }
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        assertThat(admin.get(ORDERS).<Integer>json("$.totalItems")).isEqualTo(4);

        // The orders and their lines (and the count, when the page is full).
        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"status=lost", "status=PAID", "page=-1", "size=0", "size=101"})
    void refuses_a_list_it_cannot_read(String query) {
        assertThat(admin.get(ORDERS + "?" + query).status()).isEqualTo(400);
    }

    @Test
    void only_the_admin_gets_here() {
        var id = place("approved");
        var nobody = new BackOffice(api);
        nobody.get(BackOffice.SESSION);

        assertThat(nobody.get(ORDERS).status()).isEqualTo(401);
        assertThat(nobody.get(ORDERS + "/" + id).status()).isEqualTo(401);
        assertThat(nobody.post(ORDERS + "/" + id + "/ship", null).status()).isEqualTo(401);
        assertThat(admin.forge(ORDERS + "/" + id + "/ship", null).status()).isEqualTo(403);
        assertThat(paymentOf(id).status()).isEqualTo("Authorized");
    }

    // One order

    @Test
    void shows_an_order_and_what_can_be_done_with_it() {
        var id = place("approved");

        var paid = admin.get(ORDERS + "/" + id);

        assertThat(status(paid)).isEqualTo("paid");
        assertThat(paid.<String>json("$.order.customer.email")).isEqualTo("ada@example.com");
        assertThat(paid.<String>json("$.paymentId")).isEqualTo(paymentOf(id).id.toString());
        assertThat(paid.<List<String>>json("$.actions")).containsExactly("ship", "cancel");
        assertThat(amount(paid, "$.refundable.amount")).isZero();
        assertThat(code(admin.get(ORDERS + "/" + UUID.randomUUID()))).isEqualTo("order.not_found");
    }

    // Shipping

    @Test
    void shipping_a_paid_order_takes_the_money_once() {
        var id = place("approved");

        var shipped = ship(id);
        var again = ship(id);

        assertThat(status(shipped)).isEqualTo("shipped");
        assertThat(shipped.<List<String>>json("$.actions")).containsExactly("refund");
        assertThat(amount(shipped, "$.refundable.amount")).isEqualTo(TOTAL);
        assertThat(again.status()).isEqualTo(200);
        assertThat(status(again)).isEqualTo("shipped");
        assertThat(paymentOf(id).status()).isEqualTo("Captured");
        assertThat(orchestrator.received())
                .filteredOn(sent -> sent.path().endsWith("/capture"))
                .hasSize(1);
        // Sold: it does not go back.
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @ParameterizedTest
    @CsvSource({"insufficient-funds, payment failed", "timeout, payment pending"})
    void only_a_paid_order_ships_or_is_cancelled(String testCard, String status) {
        var id = place(testCard);

        assertThat(code(ship(id))).isEqualTo("order.cannot_ship");
        assertThat(ship(id).status()).isEqualTo(409);
        assertThat(ship(id).<String>json("$.detail")).contains(status);
        assertThat(code(cancel(id))).isEqualTo("order.cannot_cancel");
    }

    @Test
    void a_capture_nobody_confirmed_is_a_503_and_the_next_try_finds_it_done() {
        var id = place("approved");
        // The orchestrator captures, but its answer comes too late.
        orchestrator.answerAfter(Duration.ofSeconds(3));
        var unconfirmed = ship(id);
        orchestrator.answerAfter(Duration.ZERO);

        assertThat(unconfirmed.status()).isEqualTo(503);
        assertThat(code(unconfirmed)).isEqualTo("order.payment_unavailable");
        assertThat(status(admin.get(ORDERS + "/" + id))).isEqualTo("paid");

        assertThat(status(ship(id))).isEqualTo("shipped");
    }

    @Test
    void an_order_whose_authorization_expired_cannot_ship_and_follows_its_payment() {
        var id = place("approved");
        orchestrator.settle(paymentOf(id), "Expired", null);

        var refused = ship(id);

        assertThat(refused.status()).isEqualTo(409);
        assertThat(code(refused)).isEqualTo("order.payment_rejected");
        assertThat(status(admin.get(ORDERS + "/" + id))).isEqualTo("cancelled");
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN));
    }

    // Cancelling

    @Test
    void cancelling_a_paid_order_releases_the_money_and_the_stock_once() {
        var id = place("approved");

        var cancelled = cancel(id);
        var again = cancel(id);
        deliver(paymentOf(id), 2);

        assertThat(status(cancelled)).isEqualTo("cancelled");
        assertThat(cancelled.<List<String>>json("$.actions")).isEmpty();
        assertThat(status(again)).isEqualTo("cancelled");
        assertThat(paymentOf(id).status()).isEqualTo("Voided");
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN));
        assertThat(code(ship(id))).isEqualTo("order.cannot_ship");
    }

    @Test
    void a_shipped_order_cannot_be_cancelled_even_when_the_store_has_not_heard_that_it_shipped() {
        var known = shipped();
        var unheard = place("approved");
        orchestrator.settle(paymentOf(unheard), "Captured", null);

        assertThat(code(cancel(known))).isEqualTo("order.cannot_cancel");
        assertThat(code(cancel(unheard))).isEqualTo("order.payment_rejected");

        assertThat(status(admin.get(ORDERS + "/" + unheard))).isEqualTo("shipped");
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN) - 2);
    }

    // Refunding

    @Test
    void a_shipped_order_is_refunded_in_parts_until_nothing_is_left() {
        var id = shipped();

        var part = refund(id, UUID.randomUUID(), 10_000_000);
        var another = refund(id, UUID.randomUUID(), 5_000_000);
        var tooMuch = refund(id, UUID.randomUUID(), TOTAL);
        var rest = refund(id, UUID.randomUUID(), TOTAL - 15_000_000);

        assertThat(status(part)).isEqualTo("partially_refunded");
        assertThat(amount(part, "$.refundable.amount")).isEqualTo(TOTAL - 10_000_000);
        assertThat(amount(another, "$.order.refunded.amount")).isEqualTo(15_000_000);
        assertThat(tooMuch.status()).isEqualTo(409);
        assertThat(code(tooMuch)).isEqualTo("order.refund_too_large");
        assertThat(status(rest)).isEqualTo("refunded");
        assertThat(rest.<List<String>>json("$.actions")).isEmpty();
        // The customer sees it too.
        assertThat(amount(api.get("/api/v1/orders/" + id), "$.refunded.amount")).isEqualTo(TOTAL);
    }

    @Test
    void the_same_refund_sent_again_gives_nothing_more_back() {
        var id = shipped();
        var refund = UUID.randomUUID();

        refund(id, refund, TOTAL);
        var again = refund(id, refund, TOTAL);
        var other = refund(id, refund, 100);

        assertThat(again.status()).isEqualTo(200);
        assertThat(status(again)).isEqualTo("refunded");
        assertThat(paymentOf(id).refunded()).isEqualTo(TOTAL);
        assertThat(other.status()).isEqualTo(409);
        assertThat(code(other)).isEqualTo("order.refund_exists");
    }

    @Test
    void a_refund_nobody_confirmed_is_done_once_when_sent_again() {
        var id = shipped();
        var refund = UUID.randomUUID();
        orchestrator.answerAfter(Duration.ofSeconds(3));
        assertThat(refund(id, refund, 1_000).status()).isEqualTo(503);
        orchestrator.answerAfter(Duration.ZERO);

        assertThat(amount(refund(id, refund, 1_000), "$.order.refunded.amount")).isEqualTo(1_000);
        assertThat(paymentOf(id).refunded()).isEqualTo(1_000);
    }

    @Test
    void webhooks_about_refunds_add_nothing_to_what_the_store_knows_and_tell_it_what_it_does_not() {
        var id = shipped();
        var payment = paymentOf(id);
        refund(id, UUID.randomUUID(), 1_000);
        deliver(payment, 3);
        assertThat(amount(admin.get(ORDERS + "/" + id), "$.order.refunded.amount"))
                .isEqualTo(1_000);

        // Its answer was lost: the webhook brings it.
        orchestrator.answerAfter(Duration.ofSeconds(3));
        refund(id, UUID.randomUUID(), 500);
        deliver(payment, 4);
        assertThat(amount(admin.get(ORDERS + "/" + id), "$.order.refunded.amount"))
                .isEqualTo(1_500);
    }

    @Test
    void only_a_shipped_order_is_refunded_and_only_a_positive_amount() {
        var paid = place("approved");

        assertThat(code(refund(paid, UUID.randomUUID(), 100))).isEqualTo("order.cannot_refund");
        assertThat(refund(paid, UUID.randomUUID(), 0).status()).isEqualTo(400);
        assertThat(refund(paid, UUID.randomUUID(), -1).status()).isEqualTo(400);
        assertThat(paymentOf(paid).refunded()).isZero();
    }

    // Releasing

    /** An order whose card was declined, though the orchestrator says now its payment is in {@code status}. */
    private UUID inConflict(String status) {
        var id = place("insufficient-funds");
        orchestrator.settle(paymentOf(id), status, null);
        deliver(paymentOf(id), 2);
        return id;
    }

    private Api.Response release(UUID order) {
        return admin.post(ORDERS + "/" + order + "/release", null);
    }

    @Test
    void an_order_whose_payment_holds_money_it_does_not_account_for_can_be_found() {
        place("insufficient-funds");
        place("approved");
        var id = inConflict("Authorized");

        var all = admin.get(ORDERS);
        var conflicts = admin.get(ORDERS + "?conflict=true");
        var order = admin.get(ORDERS + "/" + id);

        assertThat(all.<List<Boolean>>json("$.items[*].conflict")).containsExactly(true, false, false);
        assertThat(conflicts.<List<String>>json("$.items[*].id")).containsExactly(id.toString());
        assertThat(conflicts.<Integer>json("$.totalItems")).isEqualTo(1);
        assertThat(order.<String>json("$.conflictPaymentId"))
                .isEqualTo(paymentOf(id).id.toString());
        assertThat(order.<List<String>>json("$.actions")).containsExactly("release");
    }

    @ParameterizedTest
    @CsvSource({"Authorized, Voided", "Captured, Refunded"})
    void releasing_gives_the_money_back_once_and_leaves_the_order_as_it_is(String held, String released) {
        var id = inConflict(held);

        var response = release(id);
        var again = release(id);

        assertThat(response.status()).isEqualTo(200);
        assertThat(status(response)).isEqualTo("payment_failed");
        assertThat(response.<List<String>>json("$.actions")).isEmpty();
        assertThat(response.<String>json("$.conflictPaymentId")).isNull();
        assertThat(paymentOf(id).status()).isEqualTo(released);
        assertThat(again.status()).isEqualTo(200);
        assertThat(admin.get(ORDERS + "?conflict=true").<Integer>json("$.totalItems"))
                .isZero();
        // The webhook of the release is no new conflict.
        deliver(paymentOf(id), 3);
        assertThat(admin.get(ORDERS + "?conflict=true").<Integer>json("$.totalItems"))
                .isZero();
        assertThat(stock()).isEqualTo(seededStock.get(RYZEN));
    }

    @Test
    void a_release_nobody_confirmed_is_found_done_on_the_next_try() {
        var id = inConflict("Authorized");
        orchestrator.answerAfter(Duration.ofSeconds(3));
        assertThat(code(release(id))).isEqualTo("order.payment_unavailable");
        orchestrator.answerAfter(Duration.ZERO);
        orchestrator.settle(paymentOf(id), "Voided", null);

        assertThat(release(id).status()).isEqualTo(200);
        assertThat(admin.get(ORDERS + "?conflict=true").<Integer>json("$.totalItems"))
                .isZero();
    }

    @Test
    void a_payment_that_has_not_settled_stays_in_conflict() {
        var id = inConflict("Authorized");
        orchestrator.settle(paymentOf(id), "Unknown", null);

        assertThat(code(release(id))).isEqualTo("order.payment_rejected");
        assertThat(admin.get(ORDERS + "?conflict=true").<Integer>json("$.totalItems"))
                .isEqualTo(1);

        // It ends with nothing held: the event says so, and there is nothing left to release.
        orchestrator.settle(paymentOf(id), "Voided", null);
        deliver(paymentOf(id), 3);
        assertThat(admin.get(ORDERS + "?conflict=true").<Integer>json("$.totalItems"))
                .isZero();
    }

    @Test
    void an_order_without_a_conflict_has_nothing_to_release() {
        assertThat(code(release(place("approved")))).isEqualTo("order.nothing_to_release");
        assertThat(code(release(place("insufficient-funds")))).isEqualTo("order.nothing_to_release");
        assertThat(code(release(UUID.randomUUID()))).isEqualTo("order.not_found");
    }

    @Test
    void shipping_and_cancelling_at_the_same_time_does_only_one_of_them() throws Exception {
        for (var round = 0; round < 5; round++) {
            var id = place("approved");
            List<Callable<Api.Response>> both = List.of(() -> ship(id), () -> cancel(id));
            try (var threads = Executors.newFixedThreadPool(2)) {
                for (var answer : threads.invokeAll(both)) {
                    assertThat(answer.get().status()).isIn(200, 409);
                }
            }

            var expected = paymentOf(id).status().equals("Captured") ? "shipped" : "cancelled";
            assertThat(status(admin.get(ORDERS + "/" + id))).isEqualTo(expected);
        }
    }
}
