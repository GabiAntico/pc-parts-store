-- The back office (D-023).

-- What was given back of the order's payment so far, in minor units of the order's currency.
ALTER TABLE orders ADD COLUMN refunded_amount BIGINT NOT NULL DEFAULT 0 CHECK (refunded_amount >= 0);

-- The order list reads one status, newest first.
CREATE INDEX orders_status_number_idx ON orders (status, number DESC);
