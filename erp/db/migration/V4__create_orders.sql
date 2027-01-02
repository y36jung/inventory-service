CREATE TABLE orders (
    order_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     VARCHAR(100) NOT NULL CHECK (user_id ~ '\S'),
    -- Unique, so a repeated request can't save the same order twice.
    request_key VARCHAR(100) NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- The primary key covers both columns, so an order can't list the same product twice.
CREATE TABLE order_items (
    order_id   BIGINT  NOT NULL REFERENCES orders (order_id),
    product_id BIGINT  NOT NULL REFERENCES products (product_id),
    quantity   INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 1000000),
    PRIMARY KEY (order_id, product_id)
);

ALTER TABLE stock_history
    ADD COLUMN order_id BIGINT REFERENCES orders (order_id),
    DROP CONSTRAINT stock_history_movement_type_check,
    ADD CONSTRAINT stock_history_movement_type_check
        CHECK (movement_type IN ('PRODUCT_CREATED', 'RECEIVED', 'CORRECTED', 'ORDERED')),
    -- Order entries must say which order they came from, and nothing else may.
    ADD CONSTRAINT stock_history_order_id_check
        CHECK ((movement_type = 'ORDERED') = (order_id IS NOT NULL));

-- Nothing changes or deletes an order yet, so the service can only read and add.
GRANT SELECT, INSERT ON orders, order_items TO user_app;
