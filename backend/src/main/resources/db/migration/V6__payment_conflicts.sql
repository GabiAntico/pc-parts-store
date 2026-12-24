-- Releasing the money held for an order that failed (D-024).

-- The order an event is about; null for one that is about none (not_ours).
ALTER TABLE received_payment_events ADD COLUMN order_id UUID REFERENCES orders (id);

UPDATE received_payment_events event
SET order_id = orders.id
FROM orders
WHERE orders.payment_id = event.payment_id AND event.outcome <> 'not_ours';

-- The back office looks for the orders in conflict: very few, if any. A conflict that ended is kept as resolved.
CREATE INDEX received_payment_events_conflicts_idx ON received_payment_events (order_id) WHERE outcome = 'conflict';
