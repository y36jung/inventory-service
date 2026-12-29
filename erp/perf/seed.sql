-- 10,000 products with 100 receipts each: about 1 million history entries.
-- Receipts are spread across products over time, as they would be in real use.
INSERT INTO products (sku, name)
SELECT 'PERF-' || n, 'Product ' || n FROM generate_series(1, 10000) n ORDER BY n;

INSERT INTO stock (product_id, stock_count, version)
SELECT product_id, 100, 100 FROM products;

INSERT INTO stock_history (product_id, movement_type, quantity_change, resulting_count, reason, changed_by)
SELECT product_id, 'PRODUCT_CREATED', 0, 0, 'Product created', 'seed' FROM products ORDER BY product_id;

INSERT INTO stock_history
    (product_id, movement_type, quantity_change, resulting_count, reason, changed_by, request_key)
SELECT p.product_id, 'RECEIVED', 1, n, 'Received stock', 'seed', 'seed-' || p.product_id || '-' || n
FROM generate_series(1, 100) n CROSS JOIN products p ORDER BY n, p.product_id;

ANALYZE;
