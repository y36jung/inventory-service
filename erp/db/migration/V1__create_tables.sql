CREATE TABLE products (
    product_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sku        VARCHAR(64)  NOT NULL UNIQUE CHECK (sku ~ '^[A-Z0-9-]+$'),
    name       VARCHAR(200) NOT NULL CHECK (name ~ '\S'),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- product_id is the primary key, so a product can't have two stock rows.
CREATE TABLE stock (
    product_id   BIGINT PRIMARY KEY REFERENCES products (product_id),
    stock_count  INTEGER     NOT NULL DEFAULT 0 CHECK (stock_count >= 0),
    version      BIGINT      NOT NULL DEFAULT 0,
    last_updated TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE stock_history (
    history_id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id      BIGINT       NOT NULL REFERENCES products (product_id),
    movement_type   VARCHAR(30)  NOT NULL
        CHECK (movement_type IN ('PRODUCT_CREATED', 'RECEIVED', 'CORRECTED')),
    quantity_change INTEGER      NOT NULL,
    resulting_count INTEGER      NOT NULL CHECK (resulting_count >= 0),
    reason          VARCHAR(500) NOT NULL CHECK (reason ~ '\S'),
    changed_by      VARCHAR(100) NOT NULL CHECK (changed_by ~ '\S'),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    request_key     VARCHAR(100) UNIQUE,
    -- Receipts must have a request key, and nothing else may.
    CHECK ((movement_type = 'RECEIVED') = (request_key IS NOT NULL))
);
