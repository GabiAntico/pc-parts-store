package io.github.gabiantico.pcpartsstore.admin.infrastructure;

import io.github.gabiantico.pcpartsstore.admin.application.AdminCredentials;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * The admin's credentials from the environment. The password is there as it is, so hashing it slowly would protect
 * nothing: both sides are digested only to compare values of one length, in constant time.
 */
@Component
@EnableConfigurationProperties(AdminProperties.class)
class ConfiguredAdminCredentials implements AdminCredentials {

    private final boolean configured;
    private final byte[] username;
    private final byte[] password;

    ConfiguredAdminCredentials(AdminProperties properties) {
        configured = properties.hasPassword();
        username = digest(properties.username());
        password = configured ? digest(properties.password()) : null;
    }

    @Override
    public boolean isConfigured() {
        return configured;
    }

    @Override
    public boolean match(String username, String password) {
        if (!configured) {
            return false;
        }
        // & and not &&: both are always compared.
        return MessageDigest.isEqual(this.username, digest(username))
                & MessageDigest.isEqual(this.password, digest(password));
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception); // Every Java has it.
        }
    }
}
