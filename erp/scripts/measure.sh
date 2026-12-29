#!/usr/bin/env bash
# Measures how fast the service answers, with 10,000 products and 1 million history entries.
# Uses its own temporary copy of everything, so it never touches your local data. Takes about 2 minutes.
set -euo pipefail
cd "$(dirname "$0")/.."

export COMPOSE_PROJECT_NAME="erp-perf-$$"
export DB_PORT=0 SERVICE_PORT=0 # let Docker pick free ports
trap 'docker compose down --volumes --rmi local >/dev/null 2>&1' EXIT

sql() { docker compose exec -T db psql -U admin -d inventory -v ON_ERROR_STOP=1 -qAt "$@"; }

echo "Starting a temporary copy..."
docker compose up -d --build >/dev/null 2>&1
echo "Adding test data..."
sql < perf/seed.sql
echo "History entries: $(sql -c 'SELECT count(*) FROM stock_history')"

echo "Sending traffic..."
docker run --rm -i --network "${COMPOSE_PROJECT_NAME}_default" grafana/k6:1.3.0 run --quiet - < perf/baseline.js

# Every count must equal the sum of its history, and every change must have an entry.
wrong=$(sql -c "
  SELECT count(*) FROM stock s JOIN (
    SELECT product_id, sum(quantity_change) AS total, count(*) - 1 AS changes
    FROM stock_history GROUP BY product_id
  ) h USING (product_id)
  WHERE s.stock_count <> h.total OR s.version <> h.changes")
echo "Products whose stock doesn't match their history: $wrong"
[ "$wrong" = 0 ]
