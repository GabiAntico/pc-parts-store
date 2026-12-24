-- The orchestrator's webhooks (D-021).

-- The number of the last event about the order's payment that the order applied: 1, 2, 3… per payment.
ALTER TABLE orders ADD COLUMN payment_event_number INTEGER NOT NULL DEFAULT 0 CHECK (payment_event_number >= 0);

-- Every event received, by its webhook-id: the orchestrator delivers at least once, so a repeat is dropped.
-- Saved in the transaction that applies the event, so an event is never half applied, nor applied twice.
CREATE TABLE received_payment_events (
    event_id    UUID PRIMARY KEY,
    payment_id  UUID        NOT NULL,
    type        VARCHAR(40) NOT NULL,
    number      INTEGER     NOT NULL CHECK (number > 0),
    -- applied, already_known, asked (it contradicted the order, which then followed the orchestrator's answer),
    -- conflict (the order cannot follow its payment: for a person) or not_ours.
    outcome     VARCHAR(20) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL
);

-- When the job that asks again about unanswered and unknown payments last asked about the order. An order still
-- unanswered is not saved, so without it the same oldest orders would be picked on every run.
ALTER TABLE orders ADD COLUMN payment_asked_at TIMESTAMPTZ;

-- The job reads waiting orders by status, the least recently asked about first.
CREATE INDEX orders_status_asked_idx ON orders (status, payment_asked_at NULLS FIRST, updated_at);
