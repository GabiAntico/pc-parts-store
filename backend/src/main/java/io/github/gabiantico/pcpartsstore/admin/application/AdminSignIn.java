package io.github.gabiantico.pcpartsstore.admin.application;

import io.github.gabiantico.pcpartsstore.shared.application.TooManyRequestsException;
import io.github.gabiantico.pcpartsstore.shared.application.UnauthorizedException;
import io.github.gabiantico.pcpartsstore.shared.application.UnavailableException;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Lets the admin into the back office, and slows down whoever guesses the password (D-022). */
@Service
public class AdminSignIn {

    private static final Logger log = LoggerFactory.getLogger(AdminSignIn.class);

    private final AdminCredentials credentials;
    private final SignInAttempts attempts;

    AdminSignIn(AdminCredentials credentials, Clock clock) {
        this.credentials = credentials;
        this.attempts = new SignInAttempts(clock);
    }

    /**
     * Checks the admin's credentials.
     *
     * @param client the address of whoever signs in: each one has its own count of failures
     * @throws UnavailableException when no admin is configured
     * @throws TooManyRequestsException after too many failures from the same client
     * @throws UnauthorizedException for a wrong username or password, without saying which
     */
    public void signIn(String username, String password, String client) {
        if (!credentials.isConfigured()) {
            throw new BackOfficeOffException();
        }
        // Counted before the check, so guesses sent at the same time cannot all go through.
        attempts.begin(client).ifPresent(wait -> {
            throw new TooManySignInsException(wait);
        });
        if (!credentials.match(username, password)) {
            log.warn("A sign-in to the back office failed, from {}", client);
            throw new InvalidCredentialsException();
        }
        attempts.succeeded(client);
        log.info("The admin signed in to the back office, from {}", client);
    }

    static final class BackOfficeOffException extends UnavailableException {
        BackOfficeOffException() {
            super("admin.not_configured", "The back office is off: the store has no admin password.");
        }
    }

    static final class InvalidCredentialsException extends UnauthorizedException {
        InvalidCredentialsException() {
            super("admin.invalid_credentials", "The username or the password is wrong.");
        }
    }

    static final class TooManySignInsException extends TooManyRequestsException {
        TooManySignInsException(Duration retryAfter) {
            super("admin.too_many_attempts", "Too many failed sign-ins. Try again later.", retryAfter);
        }
    }
}
