#!/usr/bin/env bash
# Checks the database rules and user_app's permissions.
# Uses its own temporary database, so it never touches your local data.
set -euo pipefail
cd "$(dirname "$0")/.."

export COMPOSE_PROJECT_NAME="erp-check-$$"
export DB_PORT=0 # let Docker pick a free port
export DB_APP_PASSWORD=check-app-password
trap 'docker compose down --volumes >/dev/null 2>&1' EXIT

docker compose up -d --wait db >/dev/null 2>&1
docker compose run --rm migrate >/dev/null

failures=0

run_sql() { # login, password, sql
  docker compose exec -T -e PGPASSWORD="$2" db \
    psql -h db -U "$1" -d inventory -v ON_ERROR_STOP=1 -qAt -c "$3" 2>&1
}
app() { run_sql user_app "$DB_APP_PASSWORD" "$1"; }

report() { # passed, description, output
  if [ "$1" = yes ]; then echo "PASS  $2"; else echo "FAIL  $2: $3"; failures=$((failures + 1)); fi
}
allows() { # description, sql
  local out
  if out=$(app "$2"); then report yes "$1" ""; else report no "$1" "$out"; fi
}
rejects() { # description, expected error, sql
  local out
  if out=$(app "$3"); then report no "$1" "it was accepted"
  elif [[ "$out" == *"$2"* ]]; then report yes "$1" ""
  else report no "$1" "$out"; fi
}

HISTORY="INSERT INTO stock_history (product_id, movement_type, quantity_change, resulting_count, reason, changed_by, request_key) VALUES"
ORDER_HISTORY="INSERT INTO stock_history (product_id, movement_type, quantity_change, resulting_count, reason, changed_by, order_id) VALUES"

echo "Allowed"
allows "add a product"          "INSERT INTO products (sku, name) VALUES ('HAMMER-01', 'Hammer')"
allows "rename a product"       "UPDATE products SET name = 'Small hammer' WHERE product_id = 1"
allows "add a stock row"        "INSERT INTO stock (product_id) VALUES (1)"
allows "update a stock count"   "UPDATE stock SET stock_count = 5, version = version + 1 WHERE product_id = 1"
allows "add a receipt"          "$HISTORY (1, 'RECEIVED', 5, 5, 'Received stock', 'staff-1', 'abc')"
allows "add a correction"       "$HISTORY (1, 'CORRECTED', 0, 5, 'Recounted', 'staff-1', NULL)"
allows "read history"           "SELECT * FROM stock_history"
allows "add an order"           "INSERT INTO orders (user_id, request_key) VALUES ('sam', 'order-1')"
allows "add an order item"      "INSERT INTO order_items (order_id, product_id, quantity) VALUES (1, 1, 2)"
allows "add order history"      "$ORDER_HISTORY (1, 'ORDERED', -2, 3, 'Ordered', 'sam', 1)"

echo "Rejected by data rules"
rejects "duplicate SKU"               "products_sku_key"      "INSERT INTO products (sku, name) VALUES ('HAMMER-01', 'Copy')"
rejects "SKU containing a slash"      "products_sku_check"    "INSERT INTO products (sku, name) VALUES ('A/B', 'Slash')"
rejects "lowercase SKU"               "products_sku_check"    "INSERT INTO products (sku, name) VALUES ('hammer-01', 'Lowercase')"
rejects "second stock row"            "stock_pkey"            "INSERT INTO stock (product_id) VALUES (1)"
rejects "stock for unknown product"   "stock_product_id_fkey" "INSERT INTO stock (product_id) VALUES (999)"
rejects "negative stock"              "stock_stock_count_check" "UPDATE stock SET stock_count = -1 WHERE product_id = 1"
rejects "repeated request key"        "stock_history_request_key_key" "$HISTORY (1, 'RECEIVED', 5, 10, 'Received stock', 'staff-1', 'abc')"
rejects "receipt without a key"       "stock_history_check"   "$HISTORY (1, 'RECEIVED', 5, 10, 'Received stock', 'staff-1', NULL)"
rejects "blank reason"                "stock_history_reason_check" "$HISTORY (1, 'CORRECTED', 1, 6, '  ', 'staff-1', NULL)"
rejects "reason over 500 characters"  "value too long"        "$HISTORY (1, 'CORRECTED', 1, 6, repeat('x', 501), 'staff-1', NULL)"
rejects "repeated order"              "orders_request_key_key" "INSERT INTO orders (user_id, request_key) VALUES ('sam', 'order-1')"
rejects "same product twice in an order" "order_items_pkey"   "INSERT INTO order_items (order_id, product_id, quantity) VALUES (1, 1, 1)"
rejects "order quantity of 0"         "order_items_quantity_check" "INSERT INTO order_items (order_id, product_id, quantity) VALUES (1, 1, 0)"
rejects "order history without an order" "stock_history_order_id_check" "$ORDER_HISTORY (1, 'ORDERED', -2, 3, 'Ordered', 'sam', NULL)"
rejects "correction with an order"    "stock_history_order_id_check" "$ORDER_HISTORY (1, 'CORRECTED', -2, 3, 'Recounted', 'sam', 1)"

echo "Rejected by permissions"
rejects "edit history"             "permission denied" "UPDATE stock_history SET reason = 'edited'"
rejects "delete history"           "permission denied" "DELETE FROM stock_history"
rejects "empty history"            "permission denied" "TRUNCATE stock_history"
rejects "delete a product"         "permission denied" "DELETE FROM products"
rejects "delete stock"             "permission denied" "DELETE FROM stock"
rejects "edit an order"            "permission denied" "UPDATE orders SET user_id = 'edited'"
rejects "edit an order item"       "permission denied" "UPDATE order_items SET quantity = 1"
rejects "drop history"             "must be owner"     "DROP TABLE stock_history"
rejects "create a table"           "permission denied" "CREATE TABLE sneaky (id INT)"

# PostgreSQL only warns on this GRANT, so check that the permission is still missing afterwards.
app "GRANT UPDATE ON stock_history TO user_app" >/dev/null || true
rejects "give itself edit access"  "permission denied" "UPDATE stock_history SET reason = 'edited'"

echo "Migrations"
if out=$(docker compose run --rm migrate 2>&1) && [[ "$out" == *"up to date"* ]]; then
  report yes "running them again changes nothing" ""
else
  report no "running them again changes nothing" "$out"
fi

echo
if [ "$failures" -gt 0 ]; then echo "$failures check(s) failed"; exit 1; fi
echo "All checks passed"
