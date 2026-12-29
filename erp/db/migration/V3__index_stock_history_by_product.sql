-- Finds one product's history without reading every other product's entries.
-- history_id comes second so the entries are already in order, and the newest page needs no sorting.
CREATE INDEX stock_history_product_id_history_id_idx ON stock_history (product_id, history_id);
