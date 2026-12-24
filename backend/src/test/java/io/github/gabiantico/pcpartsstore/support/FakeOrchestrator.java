package io.github.gabiantico.pcpartsstore.support;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * The payment orchestrator's {@code POST /api/v1/payments} over real HTTP, for the tests: it creates a payment per
 * idempotency key, with the outcome of its test token, and repeats it for the same key. It can also be down, slow
 * (it creates the payment but answers too late) or answer with any status.
 */
public final class FakeOrchestrator implements AutoCloseable {

    /** Not a real key, and does not look like one. */
    public static final String API_KEY = "test-api-key";

    /** What the store sent. */
    public record Received(String apiKey, String idempotencyKey, String body) {
        public <T> T json(String path) {
            return JsonPath.read(body, path);
        }
    }

    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final Map<String, String> payments = new ConcurrentHashMap<>();
    private volatile Integer answerStatus;
    private volatile String answerCode;
    private volatile Duration delay = Duration.ZERO;

    private FakeOrchestrator(HttpServer server) {
        this.server = server;
    }

    public static FakeOrchestrator start() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            var fake = new FakeOrchestrator(server);
            server.createContext("/api/v1/payments", fake::handle);
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.start();
            return fake;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Every request so far, oldest first. */
    public List<Received> received() {
        return List.copyOf(received);
    }

    /** How many payments it created: one per idempotency key, however many times the key came. */
    public int paymentsCreated() {
        return payments.size();
    }

    /** From now on, answers {@code status} with no body and creates nothing, as when it is down (503). */
    public void answerWith(int status) {
        answerStatus = status;
        answerCode = null;
    }

    /** From now on, answers {@code status} with a problem whose code is {@code code}, and creates nothing. */
    public void answerWith(int status, String code) {
        answerStatus = status;
        answerCode = code;
    }

    /** From now on, creates the payment but answers only after {@code delay}: an answer that comes too late. */
    public void answerAfter(Duration delay) {
        this.delay = delay;
    }

    /** Back to normal, with no requests or payments. */
    public void reset() {
        received.clear();
        payments.clear();
        answerStatus = null;
        answerCode = null;
        delay = Duration.ZERO;
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var headers = exchange.getRequestHeaders();
            var key = headers.getFirst("Idempotency-Key");
            received.add(new Received(headers.getFirst("X-Api-Key"), key, body));
            var status = answerStatus;
            if (status != null) {
                var code = answerCode;
                if (code == null) {
                    exchange.sendResponseHeaders(status, -1);
                    return;
                }
                var problem = "{\"status\": %d, \"code\": \"%s\"}"
                        .formatted(status, code)
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/problem+json");
                exchange.sendResponseHeaders(status, problem.length);
                exchange.getResponseBody().write(problem);
                return;
            }
            var payment = payments.computeIfAbsent(key, ignored -> payment(body));
            sleep(delay);
            var bytes = payment.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(201, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    // The orchestrator's simulated processors decide by token (its docs/PRODUCT.md).
    private static String payment(String request) {
        String token = JsonPath.read(request, "$.paymentMethodToken");
        var outcome = switch (token) {
            case "tok_declined_insufficient_funds" -> new String[] {"Declined", "\"insufficient_funds\""};
            case "tok_declined_card_blocked" -> new String[] {"Declined", "\"card_blocked\""};
            case "tok_processor_unavailable" -> new String[] {"Failed", "\"processor_unavailable\""};
            case "tok_processor_timeout" -> new String[] {"Unknown", "\"processor_timeout\""};
            default -> new String[] {"Authorized", "null"};
        };
        long amount = ((Number) JsonPath.read(request, "$.amount")).longValue();
        return """
                {"id": "%s", "reference": "%s", "amount": %d, "currency": "%s", "status": "%s", "statusReason": %s,
                 "processor": "alpha", "attempts": [], "refunds": []}
                """.formatted(
                        UUID.randomUUID(),
                        JsonPath.read(request, "$.reference"),
                        amount,
                        JsonPath.read(request, "$.currency"),
                        outcome[0],
                        outcome[1]);
    }

    private static void sleep(Duration delay) {
        if (delay.isZero()) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
