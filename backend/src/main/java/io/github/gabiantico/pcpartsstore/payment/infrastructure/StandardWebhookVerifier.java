package io.github.gabiantico.pcpartsstore.payment.infrastructure;

import io.github.gabiantico.pcpartsstore.payment.application.WebhookVerifier;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Standard Webhooks (standardwebhooks.com), as the orchestrator signs its deliveries: HMAC-SHA256 of
 * {@code {id}.{timestamp}.{body}}, keyed with the bytes of the secret after {@code whsec_}, in base64 after
 * {@code v1,} (D-021).
 */
@Component
class StandardWebhookVerifier implements WebhookVerifier {

    static final String SECRET_PREFIX = "whsec_";

    /** The specification's tolerance, both ways: older is a replay, newer a clock far off. */
    static final Duration TOLERANCE = Duration.ofMinutes(5);

    private final byte[] key;
    private final Clock clock;

    StandardWebhookVerifier(OrchestratorProperties properties, Clock clock) {
        this.key = properties.hasWebhookSecret() ? key(properties.webhookSecret()) : null;
        this.clock = clock;
    }

    private static byte[] key(String secret) {
        if (!secret.startsWith(SECRET_PREFIX)) {
            throw new IllegalArgumentException("ORCHESTRATOR_WEBHOOK_SECRET starts with " + SECRET_PREFIX);
        }
        return Base64.getDecoder().decode(secret.substring(SECRET_PREFIX.length()));
    }

    @Override
    public boolean isConfigured() {
        return key != null;
    }

    @Override
    public Verification verify(String id, String timestamp, String signatures, String body) {
        if (key == null) {
            throw new IllegalStateException("No webhook secret: check isConfigured() first");
        }
        if (id == null || id.isBlank() || timestamp == null || signatures == null || body == null) {
            return Verification.MALFORMED;
        }
        long seconds;
        try {
            seconds = Long.parseLong(timestamp);
        } catch (NumberFormatException exception) {
            return Verification.MALFORMED;
        }
        var age = Duration.between(Instant.ofEpochSecond(seconds), clock.instant())
                .abs();
        if (age.compareTo(TOLERANCE) > 0) {
            return Verification.TOO_OLD;
        }
        var expected = sign(id, timestamp, body);
        for (var signature : signatures.split(" ")) {
            // Each is a version and a signature; v1 is the only version there is.
            if (signature.startsWith("v1,") && matches(expected, signature.substring(3))) {
                return Verification.VALID;
            }
        }
        return Verification.BAD_SIGNATURE;
    }

    private byte[] sign(String id, String timestamp, String body) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal((id + "." + timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * As text, in constant time: the time taken says nothing about how much of a forged signature was right, and
     * there is one way to write each signature (a decoder would also take spellings that differ in unused bits).
     */
    private static boolean matches(byte[] expected, String signature) {
        var written = Base64.getEncoder().encode(expected);
        return MessageDigest.isEqual(written, signature.getBytes(StandardCharsets.US_ASCII));
    }
}
