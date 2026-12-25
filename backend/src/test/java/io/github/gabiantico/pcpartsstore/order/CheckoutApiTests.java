package io.github.gabiantico.pcpartsstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gabiantico.pcpartsstore.support.Api;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestrator;
import io.github.gabiantico.pcpartsstore.support.FakeOrchestratorConfiguration;
import io.github.gabiantico.pcpartsstore.support.IntegrationTest;
import java.time.Duration;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Checkout against the catalog Flyway seeds and a fake orchestrator. Each test puts the stock back and deletes its
 * orders, so the other test classes see the seeded catalog.
 */
@IntegrationTest
class CheckoutApiTests {

    private static final String RYZEN = "amd-ryzen-7-9800x3d";
    private static final String NVME = "kingston-nv3-1tb";
    /** Two units in stock. */
    private static final String RAM = "crucial-pro-64gb-ddr5-5600";

    @Autowired
    private Api api;

    @Autowired
    private FakeOrchestrator orchestrator;

    @Autowired
    private JdbcTemplate jdbc;

    private Map<String, Integer> seededStock;

    @BeforeEach
    void rememberTheStock() {
        orchestrator.reset();
        seededStock = Map.copyOf(jdbc.query("select slug, stock from products", (rows) -> {
            var stock = new HashMap<String, Integer>();
            while (rows.next()) {
                stock.put(rows.getString("slug"), rows.getInt("stock"));
            }
            return stock;
        }));
    }

    @AfterEach
    void putTheStockBack() {
        jdbc.update("delete from order_lines");
        jdbc.update("delete from orders");
        seededStock.forEach((slug, stock) -> jdbc.update("update products set stock = ? where slug = ?", stock, slug));
    }

    private int stock(String slug) {
        return jdbc.queryForObject("select stock from products where slug = ?", Integer.class, slug);
    }

    private static String line(String product, int quantity) {
        return "{\"product\": \"%s\", \"quantity\": %d}".formatted(product, quantity);
    }

    private static String checkout(String testCard, String... lines) {
        return """
                {"customer": {"name": "Ada Lovelace", "email": "ada@example.com"},
                 "shippingAddress": {"line1": "Av. Colón 1234", "line2": "Piso 3", "city": "Córdoba",
                                     "province": "Córdoba", "postalCode": " x5000abc "},
                 "lines": [%s],
                 "testCard": "%s"}
                """.formatted(String.join(", ", lines), testCard);
    }

    /** The checkout with a card from Mercado Pago's form instead of a test card. */
    private static String mercadoPagoCheckout(String brand, String cardToken) {
        return checkout("approved", line(RYZEN, 1))
                .replace("\"testCard\": \"approved\"", """
                        "mercadoPago": {"brand": "%s", "token": "%s"}""".formatted(brand, cardToken));
    }

    private Api.Response place(UUID id, String body) {
        return api.put("/api/v1/orders/" + id, body);
    }

    @Test
    void an_approved_card_pays_the_order_and_takes_its_stock() {
        var id = UUID.randomUUID();

        var response = place(id, checkout("approved", line(RYZEN, 2), line(NVME, 1)));

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.<String>json("$.id")).isEqualTo(id.toString());
        assertThat(response.<String>json("$.status")).isEqualTo("paid");
        assertThat(response.<String>json("$.number")).matches("PCPS-\\d{6}");
        assertThat(response.<String>json("$.payment.status")).isEqualTo("authorized");
        assertThat(response.<List<String>>json("$.lines[*].name")).containsExactly("Ryzen 7 9800X3D", "NV3 1 TB");
        assertThat(response.<Integer>json("$.lines[0].total.amount")).isEqualTo(179_999_800);
        assertThat(response.<Integer>json("$.total.amount")).isEqualTo(179_999_800 + 8_999_900);
        assertThat(response.<String>json("$.total.currency")).isEqualTo("ARS");
        assertThat(response.<String>json("$.testCard.label")).isEqualTo("Approved");
        assertThat(response.<String>json("$.shippingAddress.postalCode")).isEqualTo("X5000ABC");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN) - 2);
        assertThat(stock(NVME)).isEqualTo(seededStock.get(NVME) - 1);

        var sent = orchestrator.received().getFirst();
        assertThat(sent.apiKey()).isEqualTo(FakeOrchestrator.API_KEY);
        assertThat(sent.idempotencyKey()).isEqualTo("order-" + id);
        assertThat(sent.<Integer>json("$.amount")).isEqualTo(179_999_800 + 8_999_900);
        assertThat(sent.<String>json("$.currency")).isEqualTo("ARS");
        assertThat(sent.<String>json("$.paymentMethodToken")).isEqualTo("tok_approved");
        assertThat(sent.<String>json("$.reference")).isEqualTo(response.json("$.number"));

        var read = api.get("/api/v1/orders/" + id);
        assertThat(read.status()).isEqualTo(200);
        assertThat(read.<String>json("$.status")).isEqualTo("paid");
        assertThat(read.<String>json("$.customer.email")).isEqualTo("ada@example.com");
    }

    @Test
    void a_declined_card_fails_the_order_and_puts_the_stock_back() {
        var response = place(UUID.randomUUID(), checkout("insufficient-funds", line(RYZEN, 1)));

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.<String>json("$.status")).isEqualTo("payment_failed");
        assertThat(response.<String>json("$.payment.status")).isEqualTo("declined");
        assertThat(response.<String>json("$.payment.reason")).isEqualTo("insufficient_funds");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN));
    }

    @Test
    void a_processor_that_is_down_fails_the_order_and_puts_the_stock_back() {
        var response = place(UUID.randomUUID(), checkout("processor-down", line(RYZEN, 1)));

        assertThat(response.<String>json("$.status")).isEqualTo("payment_failed");
        assertThat(response.<String>json("$.payment.status")).isEqualTo("failed");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN));
    }

    @Test
    void an_unknown_payment_keeps_the_stock_while_the_store_waits() {
        var response = place(UUID.randomUUID(), checkout("timeout", line(RYZEN, 1)));

        assertThat(response.<String>json("$.status")).isEqualTo("payment_pending");
        assertThat(response.<String>json("$.payment.status")).isEqualTo("unknown");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @Test
    void a_payment_the_orchestrator_refuses_fails_the_order_and_puts_the_stock_back() {
        var id = UUID.randomUUID();
        var body = checkout("approved", line(RYZEN, 1));
        orchestrator.answerWith(400, "validation.failed");

        var response = place(id, body);
        orchestrator.reset();
        var again = place(id, body);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.<String>json("$.status")).isEqualTo("payment_failed");
        assertThat(response.<String>json("$.payment.status")).isEqualTo("refused");
        assertThat(response.<String>json("$.payment.reason")).isEqualTo("orchestrator_400");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN));
        // Failed is final: sending it again asks for nothing.
        assertThat(again.<String>json("$.status")).isEqualTo("payment_failed");
        assertThat(orchestrator.received()).isEmpty();
    }

    @Test
    void a_rejected_api_key_keeps_the_order_awaiting_its_payment() {
        orchestrator.answerWith(401);

        var response = place(UUID.randomUUID(), checkout("approved", line(RYZEN, 1)));

        assertThat(response.<String>json("$.status")).isEqualTo("awaiting_payment");
        assertThat(response.<Object>json("$.payment")).isNull();
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @Test
    void sending_a_paid_order_again_returns_it_and_charges_nothing() {
        var id = UUID.randomUUID();
        var body = checkout("approved", line(RYZEN, 1));
        var first = place(id, body);

        var again = place(id, body);

        assertThat(again.status()).isEqualTo(200);
        assertThat(again.<String>json("$.number")).isEqualTo(first.json("$.number"));
        assertThat(again.<String>json("$.status")).isEqualTo("paid");
        assertThat(orchestrator.received()).hasSize(1);
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @Test
    void an_unanswered_payment_is_completed_by_sending_the_order_again_with_the_same_key() {
        var id = UUID.randomUUID();
        var body = checkout("approved", line(RYZEN, 1));

        // Down: nothing created. Then slow: created, but the answer comes after the store stopped waiting.
        orchestrator.answerWith(503);
        var down = place(id, body);
        orchestrator.reset();
        orchestrator.answerAfter(Duration.ofSeconds(3));
        var slow = place(id, body);
        orchestrator.answerAfter(Duration.ZERO);
        var answered = place(id, body);

        assertThat(down.status()).isEqualTo(201);
        assertThat(down.<String>json("$.status")).isEqualTo("awaiting_payment");
        assertThat(down.<Object>json("$.payment")).isNull();
        assertThat(slow.status()).isEqualTo(200);
        assertThat(slow.<String>json("$.status")).isEqualTo("awaiting_payment");
        assertThat(answered.<String>json("$.status")).isEqualTo("paid");
        assertThat(orchestrator.received())
                .extracting(FakeOrchestrator.Received::idempotencyKey)
                .containsOnly("order-" + id)
                .hasSize(2);
        assertThat(orchestrator.paymentsCreated()).isEqualTo(1);
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @Test
    void an_unknown_payment_is_asked_about_again_when_the_order_comes_again() {
        var id = UUID.randomUUID();
        var body = checkout("timeout", line(RYZEN, 1));
        place(id, body);

        var again = place(id, body);

        assertThat(again.<String>json("$.status")).isEqualTo("payment_pending");
        assertThat(orchestrator.received()).hasSize(2);
        assertThat(orchestrator.paymentsCreated()).isEqualTo(1);
    }

    @Test
    void trying_the_payment_again_needs_only_the_order() {
        var id = UUID.randomUUID();
        orchestrator.answerWith(503);
        place(id, checkout("approved", line(RYZEN, 1)));
        orchestrator.reset();

        var paid = api.post("/api/v1/orders/" + id + "/payment", "");
        var again = api.post("/api/v1/orders/" + id + "/payment", "");

        assertThat(paid.status()).isEqualTo(200);
        assertThat(paid.<String>json("$.status")).isEqualTo("paid");
        assertThat(paid.header("Cache-Control")).isEqualTo("no-store");
        // Paid: the second one asked for nothing.
        assertThat(again.<String>json("$.status")).isEqualTo("paid");
        var sent = orchestrator.received();
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst().idempotencyKey()).isEqualTo("order-" + id);
        assertThat(sent.getFirst().<String>json("$.paymentMethodToken")).isEqualTo("tok_approved");
    }

    @Test
    void trying_the_payment_of_an_unknown_order_is_404() {
        var response = api.post("/api/v1/orders/" + UUID.randomUUID() + "/payment", "");

        assertThat(response.status()).isEqualTo(404);
        assertThat(response.<String>json("$.code")).isEqualTo("order.not_found");
    }

    @Test
    void the_same_order_id_with_another_cart_is_a_conflict() {
        var id = UUID.randomUUID();
        place(id, checkout("approved", line(RYZEN, 1)));

        var other = place(id, checkout("approved", line(RYZEN, 2)));

        assertThat(other.status()).isEqualTo(409);
        assertThat(other.<String>json("$.code")).isEqualTo("checkout.order_exists");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN) - 1);
    }

    @Test
    void a_cart_beyond_the_stock_places_no_order_and_takes_nothing() {
        var id = UUID.randomUUID();

        var response = place(id, checkout("approved", line(NVME, 1), line(RAM, 3)));

        assertThat(response.status()).isEqualTo(409);
        assertThat(response.<String>json("$.code")).isEqualTo("checkout.cart_not_ready");
        assertThat(stock(NVME)).isEqualTo(seededStock.get(NVME));
        assertThat(api.get("/api/v1/orders/" + id).status()).isEqualTo(404);
        assertThat(orchestrator.received()).isEmpty();
    }

    @Test
    void two_checkouts_for_the_last_units_sell_them_once() throws Exception {
        Callable<Integer> checkout = () ->
                place(UUID.randomUUID(), checkout("approved", line(RAM, 2))).status();

        List<Integer> statuses;
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = threads.submit(checkout);
            var second = threads.submit(checkout);
            statuses = List.of(first.get(), second.get());
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(stock(RAM)).isZero();
        assertThat(orchestrator.received()).hasSize(1);
    }

    // Whoever has an order's id can read it, so it must be random (D-019): nil, version 1 (time based) and version
    // 4 with the wrong variant are refused.
    @ParameterizedTest
    @ValueSource(
            strings = {
                "00000000-0000-0000-0000-000000000000",
                "a8098c1a-f86e-11da-bd1a-00112444be1e",
                "0b6f5c1e-8c1f-4f57-1d1a-3a7e2c9b1d10"
            })
    void an_order_id_that_is_not_random_is_refused(String id) {
        var response = place(UUID.fromString(id), checkout("approved", line(RYZEN, 1)));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.<String>json("$.code")).isEqualTo("checkout.invalid_order_id");
        assertThat(stock(RYZEN)).isEqualTo(seededStock.get(RYZEN));
    }

    @Test
    void an_order_is_never_kept_by_a_cache() {
        var id = UUID.randomUUID();

        assertThat(place(id, checkout("approved", line(RYZEN, 1))).header("Cache-Control"))
                .isEqualTo("no-store");
        assertThat(api.get("/api/v1/orders/" + id).header("Cache-Control")).isEqualTo("no-store");
    }

    @Test
    void an_unknown_test_card_is_refused_with_a_code() {
        var response = place(UUID.randomUUID(), checkout("platinum", line(RYZEN, 1)));

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.<String>json("$.code")).isEqualTo("checkout.unknown_test_card");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"customer\": {\"name\": \"Ada\", \"email\": \"not-an-email\"}}", "{}", "not json"})
    void a_malformed_checkout_is_a_400_problem(String body) {
        var response = place(UUID.randomUUID(), body);

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.contentType()).startsWith("application/problem+json");
    }

    @ParameterizedTest
    @ValueSource(strings = {"500", "X5000", "50000ABC", ""})
    void a_postal_code_is_four_digits_or_a_cpa(String postalCode) {
        var body = checkout("approved", line(RYZEN, 1)).replace(" x5000abc ", postalCode);

        assertThat(place(UUID.randomUUID(), body).status()).isEqualTo(400);
    }

    @Test
    void an_order_with_no_lines_is_a_400_problem() {
        assertThat(place(UUID.randomUUID(), checkout("approved")).status()).isEqualTo(400);
    }

    @Test
    void an_unknown_order_is_404_with_a_code_and_a_bad_id_400() {
        var unknown = api.get("/api/v1/orders/" + UUID.randomUUID());

        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.<String>json("$.code")).isEqualTo("order.not_found");
        assertThat(api.get("/api/v1/orders/order-1").status()).isEqualTo(400);
    }

    @Test
    void a_card_from_mercado_pagos_form_is_sent_as_its_token_and_never_given_back() {
        var id = UUID.randomUUID();
        var cardToken = "a".repeat(32);

        var response = place(id, mercadoPagoCheckout("visa", cardToken));
        var again = place(id, mercadoPagoCheckout("visa", cardToken));
        var another = place(id, mercadoPagoCheckout("visa", "b".repeat(32)));

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.<String>json("$.status")).isEqualTo("paid");
        assertThat(response.<String>json("$.mercadoPago.brand")).isEqualTo("visa");
        assertThat(response.<Object>json("$.testCard")).isNull();
        assertThat(response.body()).doesNotContain(cardToken);
        assertThat(orchestrator.received().getFirst().<String>json("$.paymentMethodToken"))
                .isEqualTo("mp:visa:" + cardToken);
        assertThat(again.status()).isEqualTo(200);
        assertThat(another.status()).isEqualTo(409);
        assertThat(orchestrator.received()).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"VISA, 32", "visa, 31", "visa, 34", "'', 32"})
    void a_card_mercado_pago_would_not_send_is_a_400_problem(String brand, int length) {
        var response = place(UUID.randomUUID(), mercadoPagoCheckout(brand, "a".repeat(length)));

        assertThat(response.status()).isEqualTo(400);
        assertThat(orchestrator.received()).isEmpty();
    }

    @Test
    void a_checkout_has_exactly_one_card() {
        var one = mercadoPagoCheckout("visa", "a".repeat(32));
        var both = one.replace("\"mercadoPago\"", "\"testCard\": \"approved\", \"mercadoPago\"");
        var none = checkout("approved", line(RYZEN, 1)).replace("\"approved\"", "null");

        for (var body : List.of(both, none)) {
            var response = place(UUID.randomUUID(), body);
            assertThat(response.status()).isEqualTo(400);
            assertThat(response.<String>json("$.code")).isEqualTo("checkout.one_card");
        }
    }

    @Test
    void offers_mercado_pago_with_its_public_key() {
        var response = api.get("/api/v1/payment-options");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<String>json("$.mercadoPago.publicKey"))
                .isEqualTo(FakeOrchestratorConfiguration.MERCADO_PAGO_PUBLIC_KEY);
    }

    @Test
    void lists_the_test_cards_by_name() {
        var response = api.get("/api/v1/test-cards");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.<List<String>>json("$[*].id"))
                .containsExactly(
                        "approved", "insufficient-funds", "card-blocked", "processor-down", "failover", "timeout");
        assertThat(response.<String>json("$[0].label")).isEqualTo("Approved");
        assertThat(response.body()).doesNotContain("tok_");
        assertThat(api.get("/api/v1/test-cards", "es").<List<String>>json("$[*].label"))
                .containsExactly(
                        "Aprobada",
                        "Fondos insuficientes",
                        "Tarjeta bloqueada",
                        "Procesador caído",
                        "Cambio de procesador",
                        "Sin respuesta");
    }
}
