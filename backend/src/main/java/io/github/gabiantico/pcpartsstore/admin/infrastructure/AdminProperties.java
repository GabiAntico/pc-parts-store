package io.github.gabiantico.pcpartsstore.admin.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The admin of the back office (D-022), from the environment ({@code ADMIN_USERNAME}, {@code ADMIN_PASSWORD}).
 * Without a password the back office is off. The password is never logged.
 */
@ConfigurationProperties("store.admin")
record AdminProperties(@DefaultValue("admin") String username, String password) {

    static final int MIN_PASSWORD = 12;

    AdminProperties {
        if (password != null && !password.isBlank() && password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("ADMIN_PASSWORD needs at least " + MIN_PASSWORD + " characters");
        }
    }

    boolean hasPassword() {
        return password != null && !password.isBlank();
    }

    /** Keeps the password out of logs and error messages. */
    @Override
    public String toString() {
        return "AdminProperties[username=" + username + ", password=" + (hasPassword() ? "(set)" : "(none)") + "]";
    }
}
