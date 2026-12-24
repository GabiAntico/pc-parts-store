package io.github.gabiantico.pcpartsstore.admin.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Failed sign-ins by client: a few per window, then none until it ends. Kept in memory: the store runs as one
 * instance, and a restart only forgets the count.
 */
final class SignInAttempts {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(5);

    /** Beyond this many clients the oldest is forgotten, so guessing from many addresses cannot fill the memory. */
    static final int MAX_CLIENTS = 10_000;

    private final Clock clock;
    private final Map<String, Window> windows = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
            return size() > MAX_CLIENTS;
        }
    };

    SignInAttempts(Clock clock) {
        this.clock = clock;
    }

    /**
     * Counts an attempt as failed until {@link #succeeded} says otherwise.
     *
     * @return how long the client has to wait, when it may not try now
     */
    synchronized Optional<Duration> begin(String client) {
        var now = clock.instant();
        var window = windows.get(client);
        if (window == null || !now.isBefore(window.end())) {
            // Removed first, so the new window goes to the back of the line.
            windows.remove(client);
            windows.put(client, new Window(now.plus(WINDOW), 1));
            return Optional.empty();
        }
        if (window.failures() >= MAX_FAILURES) {
            return Optional.of(Duration.between(now, window.end()));
        }
        windows.put(client, new Window(window.end(), window.failures() + 1));
        return Optional.empty();
    }

    synchronized void succeeded(String client) {
        windows.remove(client);
    }

    private record Window(Instant end, int failures) {}
}
