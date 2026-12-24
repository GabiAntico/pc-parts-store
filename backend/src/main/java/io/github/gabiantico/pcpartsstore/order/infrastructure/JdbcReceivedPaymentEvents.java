package io.github.gabiantico.pcpartsstore.order.infrastructure;

import io.github.gabiantico.pcpartsstore.order.application.ReceivedPaymentEvent;
import io.github.gabiantico.pcpartsstore.order.application.ReceivedPaymentEvents;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

/** In {@code received_payment_events}, through the transaction the event is applied in. */
@Repository
class JdbcReceivedPaymentEvents implements ReceivedPaymentEvents {

    private final JdbcTemplate jdbc;

    JdbcReceivedPaymentEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean add(ReceivedPaymentEvent event, UUID orderId, String outcome, Instant receivedAt) {
        // ON CONFLICT: two deliveries of one event at the same time keep it once, and the second learns it.
        return jdbc.update(
                        """
                        INSERT INTO received_payment_events (event_id, payment_id, order_id, type, number, outcome, received_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (event_id) DO NOTHING
                        """,
                        event.eventId(),
                        event.paymentId(),
                        orderId,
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

    @Override
    public Map<UUID, UUID> conflicts(Collection<UUID> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        var found = new HashMap<UUID, UUID>();
        jdbc.query(
                "SELECT order_id, payment_id FROM received_payment_events"
                        + " WHERE outcome = 'conflict' AND order_id = ANY (?) ORDER BY received_at",
                (RowCallbackHandler) row ->
                        found.put(row.getObject("order_id", UUID.class), row.getObject("payment_id", UUID.class)),
                (Object) orderIds.toArray(UUID[]::new));
        return found;
    }

    @Override
    public List<UUID> ordersInConflict() {
        return jdbc.queryForList(
                "SELECT DISTINCT order_id FROM received_payment_events"
                        + " WHERE outcome = 'conflict' AND order_id IS NOT NULL",
                UUID.class);
    }

    @Override
    public boolean hadConflict(UUID orderId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM received_payment_events WHERE outcome = 'resolved' AND order_id = ?)",
                Boolean.class,
                orderId));
    }

    @Override
    public void resolveConflicts(UUID orderId) {
        jdbc.update(
                "UPDATE received_payment_events SET outcome = 'resolved' WHERE outcome = 'conflict' AND order_id = ?",
                orderId);
    }
}
