package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.application.CheckoutService;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Every minute, asks the orchestrator again about orders still awaiting an answer, or with an unknown payment, for
 * a minute or more (D-021). Off with {@code store.payments.ask-again.enabled=false}, as in the tests, which call
 * {@link CheckoutService#askAgain} themselves.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "store.payments.ask-again.enabled", havingValue = "true", matchIfMissing = true)
class AskAgainSchedule {

    private static final Logger log = LoggerFactory.getLogger(AskAgainSchedule.class);

    /** Orders a run asks about at most: the rest wait for the next one. */
    static final int BATCH = 20;

    private final CheckoutService checkout;
    private final Duration quietFor;

    AskAgainSchedule(CheckoutService checkout, @Value("${store.payments.ask-again.after:60s}") Duration quietFor) {
        this.checkout = checkout;
        this.quietFor = quietFor;
    }

    @Scheduled(
            fixedDelayString = "${store.payments.ask-again.every:60s}",
            initialDelayString = "${store.payments.ask-again.every:60s}")
    void askAgain() {
        try {
            var asked = checkout.askAgain(quietFor, BATCH);
            if (asked > 0) {
                log.info("Asked the orchestrator again about {} orders", asked);
            }
        } catch (RuntimeException exception) {
            // The next run tries again; a failure here must not stop the schedule.
            log.error("Asking the orchestrator again failed", exception);
        }
    }
}
