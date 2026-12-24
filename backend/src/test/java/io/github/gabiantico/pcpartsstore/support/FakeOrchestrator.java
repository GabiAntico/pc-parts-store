package io.github.gabiantico.pcpartsstore.support;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * The payment orchestrator's payments API over real HTTP, for the tests: it creates a payment per
 * idempotency key, with the outcome of its test token, and repeats it for the same key. It can also be down, slow
 * (it does what it was asked but answers too late) or answer with any status.
 */
public final class FakeOrchestrator implements AutoCloseable {

    /** Not a real key, and does not look like one. */
    public static final String API_KEY = "test-api-key";

    /** The secret its webhooks are signed with: 32 bytes of 0x01, in base64 after whsec_. Not a real secret. */
    public static final String WEBHOOK_SECRET = "whsec_AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=";

    /** What the store sent. */
    public record Received(String method, String path, String apiKey, String idempotencyKey, String body) {
        public <T> T json(String path) {
            return JsonPath.read(body, path);
        }
    }

    private static final Pattern OPERATION = Pattern.compile("/api/v1/payments/([^/]+)/(capture|void|refunds)");

    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final Map<String, Payment> payments = new ConcurrentHashMap<>();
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
            var path = exchange.getRequestURI().getPath();
            received.add(new Received(exchange.getRequestMethod(), path, headers.getFirst("X-Api-Key"), key, body));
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
            if ("GET".equals(exchange.getRequestMethod())) {
                // GET /api/v1/payments/{id}: the payment as it is now.
                var found = byId(path.substring("/api/v1/payments/".length()));
                if (found.isEmpty()) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                send(exchange, 200, found.get().json());
                return;
            }
            var operation = OPERATION.matcher(path);
            if (operation.matches()) {
                var found = byId(operation.group(1));
                if (found.isEmpty()) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                operate(exchange, found.get(), operation.group(2), key, body);
                return;
            }
            // A repeat of a key answers with the payment as it is now, as the orchestrator does.
            var payment = payments.computeIfAbsent(key, ignored -> payment(body));
            sleep(delay);
            send(exchange, 201, payment.json());
        }
    }

    private Optional<Payment> byId(String id) {
        return payments.values().stream()
                .filter(each -> each.id.toString().equals(id))
                .findFirst();
    }

    /** Captures, voids or refunds, with the orchestrator's rules and error codes. */
    private void operate(HttpExchange exchange, Payment payment, String operation, String key, String body)
            throws IOException {
        String broken = null;
        synchronized (payment) {
            switch (operation) {
                case "capture", "void" -> {
                    if (payment.status.equals("Authorized")) {
                        payment.status = operation.equals("capture") ? "Captured" : "Voided";
                    } else {
                        broken = "payment.invalid_transition";
                    }
                }
                default -> broken = payment.refund(key, ((Number) JsonPath.read(body, "$.amount")).longValue());
            }
        }
        sleep(delay);
        if (broken != null) {
            var status = broken.equals("payment.invalid_transition") ? 409 : 422;
            send(exchange, status, "{\"status\": %d, \"code\": \"%s\"}".formatted(status, broken));
        } else if (operation.equals("refunds")) {
            send(
                    exchange,
                    201,
                    "{\"id\": \"%s\", \"paymentId\": \"%s\", \"paymentStatus\": \"%s\", \"paymentRefundedAmount\": %d}"
                            .formatted(UUID.randomUUID(), payment.id, payment.status, payment.refunded()));
        } else {
            send(exchange, 200, payment.json());
        }
    }

    private static void send(HttpExchange exchange, int status, String json) throws IOException {
        var bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders()
                .set("Content-Type", status < 400 ? "application/json" : "application/problem+json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    /** A payment the fake created, with its status as it is now. */
    public static final class Payment {
        public final UUID id = UUID.randomUUID();
        public final String reference;
        public final long amount;
        public final String currency;
        private volatile String status;
        private volatile String reason;
        private final Map<String, Long> refunds = new ConcurrentHashMap<>();

        public Payment(String reference, long amount, String currency, String status, String reason) {
            this.reference = reference;
            this.amount = amount;
            this.currency = currency;
            this.status = status;
            this.reason = reason;
        }

        public String status() {
            return status;
        }

        public String reason() {
            return reason;
        }

        public long refunded() {
            return refunds.values().stream().mapToLong(Long::longValue).sum();
        }

        /** The code of the rule it breaks, or null when it is refunded, now or before with the same key. */
        private String refund(String key, long part) {
            var before = refunds.get(key);
            if (before != null) {
                return before == part ? null : "idempotency.key_reused";
            }
            if (!status.equals("Captured") && !status.equals("PartiallyRefunded")) {
                return "payment.invalid_transition";
            }
            if (refunded() + part > amount) {
                return "payment.refund_exceeds_captured_amount";
            }
            refunds.put(key, part);
            status = refunded() == amount ? "Refunded" : "PartiallyRefunded";
            return null;
        }

        String json() {
            return """
                    {"id": "%s", "reference": "%s", "amount": %d, "currency": "%s", "status": "%s", "statusReason": %s,
                     "refundedAmount": %d, "processor": "alpha", "attempts": [], "refunds": []}
                    """.formatted(
                            id,
                            reference,
                            amount,
                            currency,
                            status,
                            reason == null ? "null" : "\"" + reason + "\"",
                            refunded());
        }
    }

    /** Keeps a payment the tests made, so it can be asked about (GET). */
    public void keep(Payment payment) {
        payments.put("kept-" + payment.id, payment);
    }

    /** The payment created for an idempotency key, if any. */
    public Payment paymentFor(String idempotencyKey) {
        return payments.get(idempotencyKey);
    }

    /** Changes a payment's status, as the orchestrator's own jobs do (a timeout resolved, an authorization expired). */
    public void settle(Payment payment, String status, String reason) {
        payment.status = status;
        payment.reason = reason;
    }

    // The orchestrator's simulated processors decide by token (its docs/PRODUCT.md).
    private static Payment payment(String request) {
        String token = JsonPath.read(request, "$.paymentMethodToken");
        var outcome = switch (token) {
            case "tok_declined_insufficient_funds" -> new String[] {"Declined", "insufficient_funds"};
            case "tok_declined_card_blocked" -> new String[] {"Declined", "card_blocked"};
            case "tok_processor_unavailable" -> new String[] {"Failed", "processor_unavailable"};
            case "tok_processor_timeout" -> new String[] {"Unknown", "processor_timeout"};
            default -> new String[] {"Authorized", null};
        };
        long amount = ((Number) JsonPath.read(request, "$.amount")).longValue();
        return new Payment(
                JsonPath.read(request, "$.reference"),
                amount,
                JsonPath.read(request, "$.currency"),
                outcome[0],
                outcome[1]);
    }

    /**
     * A webhook delivery of an event about {@code payment}, signed with {@link #WEBHOOK_SECRET} as the orchestrator
     * signs it: its headers and its body.
     */
    public static Delivery delivery(Payment payment, String status, String reason, int number, Instant signedAt) {
        var eventId = UUID.randomUUID();
        var type = "payment." + status.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
        var body = """
                {"id":"%s","type":"%s","number":%d,"occurredAt":"%s","data":{"paymentId":"%s","reference":"%s","status":"%s","amount":%d,"currency":"%s","refundedAmount":%d,"statusReason":%s,"processor":"alpha"}}""".formatted(
                        eventId,
                        type,
                        number,
                        signedAt,
                        payment.id,
                        payment.reference,
                        status,
                        payment.amount,
                        payment.currency,
                        payment.refunded(),
                        reason == null ? "null" : "\"" + reason + "\"");
        return Delivery.signed(eventId.toString(), signedAt.getEpochSecond(), body, WEBHOOK_SECRET);
    }

    /** A webhook delivery: what the orchestrator sends to the store. */
    public record Delivery(String id, String timestamp, String signature, String body) {

        public static Delivery signed(String id, long timestamp, String body, String secret) {
            try {
                var mac = Mac.getInstance("HmacSHA256");
                mac.init(new SecretKeySpec(
                        Base64.getDecoder().decode(secret.substring("whsec_".length())), "HmacSHA256"));
                var signed = mac.doFinal((id + "." + timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
                return new Delivery(
                        id,
                        Long.toString(timestamp),
                        "v1," + Base64.getEncoder().encodeToString(signed),
                        body);
            } catch (GeneralSecurityException exception) {
                throw new IllegalStateException(exception);
            }
        }

        public Map<String, String> headers() {
            return Map.of("webhook-id", id, "webhook-timestamp", timestamp, "webhook-signature", signature);
        }

        /** The same delivery with another body, its signature kept: as if changed on the way. */
        public Delivery withBody(String other) {
            return new Delivery(id, timestamp, signature, other);
        }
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
