-- The catalog (docs/PRODUCT.md): categories, products and their main specifications.

CREATE TABLE categories (
    id       SMALLINT PRIMARY KEY,
    slug     VARCHAR(60)  NOT NULL UNIQUE,
    name     VARCHAR(100) NOT NULL,
    position SMALLINT     NOT NULL UNIQUE
);

CREATE TABLE products (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug           VARCHAR(120) NOT NULL UNIQUE,
    category_id    SMALLINT     NOT NULL REFERENCES categories (id),
    -- The "C" collation sorts the same on every PostgreSQL, whatever its locale: lists stay in one order.
    name           VARCHAR(200) COLLATE "C" NOT NULL,
    brand          VARCHAR(100) COLLATE "C" NOT NULL,
    description    VARCHAR(1000) NOT NULL,
    -- Money is minor units plus an ISO 4217 currency (golden rule 3).
    price_amount   BIGINT       NOT NULL CHECK (price_amount > 0),
    price_currency VARCHAR(3)   NOT NULL CHECK (price_currency ~ '^[A-Z]{3}$'),
    stock          INTEGER      NOT NULL CHECK (stock >= 0),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- A category's page, by brand and name (ignoring case, as the API sorts) or by price.
CREATE INDEX products_category_brand_idx ON products (category_id, lower(brand), lower(name));
CREATE INDEX products_category_price_idx ON products (category_id, price_amount);

CREATE TABLE product_specs (
    product_id UUID         NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    position   INTEGER      NOT NULL,
    name       VARCHAR(100) NOT NULL,
    spec_value VARCHAR(200) NOT NULL,
    PRIMARY KEY (product_id, position)
);
