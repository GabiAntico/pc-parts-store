package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.application.ReceivedPaymentEvent;
import io.github.gabiantico.pcpartsstore.order.application.ReceivedPaymentEvents;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** In {@code received_payment_events}, through the transaction the event is applied in. */
@Repository
class JdbcReceivedPaymentEvents implements ReceivedPaymentEvents {

    private final JdbcTemplate jdbc;

    JdbcReceivedPaymentEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean add(ReceivedPaymentEvent event, String outcome, Instant receivedAt) {
        // ON CONFLICT: two deliveries of one event at the same time keep it once, and the second learns it.
        return jdbc.update(
                        """
                        INSERT INTO received_payment_events (event_id, payment_id, type, number, outcome, received_at)
                        VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (event_id) DO NOTHING
                        """,
                        event.eventId(),
                        event.paymentId(),
                        event.type(),
                        event.number(),
                        outcome,
                        Timestamp.from(receivedAt))
                == 1;
    }

    @Override
    public boolean contains(UUID eventId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM received_payment_events WHERE event_id = ?)", Boolean.class, eventId));
    }
}
