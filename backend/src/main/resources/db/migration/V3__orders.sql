-- Orders and their lines (D-019). An order's status follows its one payment and only moves forward.

-- Order numbers for people, such as PCPS-001001: the payment's reference in the orchestrator.
CREATE SEQUENCE order_numbers START WITH 1001;

CREATE TABLE orders (
    -- Chosen by the browser when the checkout opens: a repeated request is the same order (D-019).
    id                    UUID PRIMARY KEY,
    number                BIGINT       NOT NULL UNIQUE,
    status                VARCHAR(20)  NOT NULL CHECK (status IN (
                              'AWAITING_PAYMENT', 'PAYMENT_PENDING', 'PAID', 'PAYMENT_FAILED',
                              'SHIPPED', 'CANCELLED', 'PARTIALLY_REFUNDED', 'REFUNDED')),
    customer_name         VARCHAR(100) NOT NULL,
    customer_email        VARCHAR(254) NOT NULL,
    address_line1         VARCHAR(200) NOT NULL,
    address_line2         VARCHAR(200),
    city                  VARCHAR(100) NOT NULL,
    province              VARCHAR(100) NOT NULL,
    postal_code           VARCHAR(10)  NOT NULL,
    total_amount          BIGINT       NOT NULL CHECK (total_amount > 0),
    currency              VARCHAR(3)   NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    -- A test token of the orchestrator, never card data (D-011).
    payment_method_token  VARCHAR(64)  NOT NULL,
    -- Null until the orchestrator answers. One payment per order, one order per payment.
    payment_id            UUID UNIQUE,
    payment_status        VARCHAR(20),
    payment_status_reason VARCHAR(100),
    created_at            TIMESTAMPTZ  NOT NULL,
    updated_at            TIMESTAMPTZ  NOT NULL,
    -- Two answers about one payment are never both applied (optimistic locking).
    version               BIGINT       NOT NULL DEFAULT 0
);

-- A product's name and price as they were sold: later catalog changes do not change an order.
CREATE TABLE order_lines (
    order_id          UUID         NOT NULL REFERENCES orders (id),
    position          INTEGER      NOT NULL,
    product_id        UUID         NOT NULL REFERENCES products (id),
    product_slug      VARCHAR(120) NOT NULL,
    product_name      VARCHAR(200) NOT NULL,
    product_brand     VARCHAR(100) NOT NULL,
    unit_price_amount BIGINT       NOT NULL CHECK (unit_price_amount > 0),
    quantity          INTEGER      NOT NULL CHECK (quantity BETWEEN 1 AND 10),
    PRIMARY KEY (order_id, position)
);

CREATE INDEX order_lines_product_idx ON order_lines (product_id);
