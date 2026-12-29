# Performance baseline

Measured on 2026-12-29, at the end of Ticket 0. Later changes are compared against these numbers.

**Target:** 500 requests per second, with 95% answered in under 200 ms.

**Result:** every action meets the target.

| Action | Requests/second answered | p50 | p95 | p99 |
|---|---|---|---|---|
| See stock | 500 | 0.6 ms | 1.3 ms | 2.3 ms |
| Receive stock | 500 | 0.9 ms | 1.3 ms | 2.0 ms |
| Correct stock | 500 | 0.7 ms | 1.0 ms | 1.4 ms |
| View history | 500 | 0.8 ms | 1.4 ms | 2.3 ms |
| Mix: 90% see, 8% receive, 2% correct | 511 | 0.6 ms | 2.0 ms | 3.2 ms |
| Same mix, as fast as possible (50 users) | about 40,100 | 0.9 ms | 3.4 ms | 5.2 ms |

No requests failed. Afterwards, every product's stock still matched its history.

## What we fixed: viewing history

The first run missed the target for viewing history. PostgreSQL read nearly the whole history table to find one product's entries. Migration `V3` added an index on `(product_id, history_id)`.

| View history | Before | After |
|---|---|---|
| Requests/second answered (500 sent) | under 300 | 500 |
| p50 | 1,056 ms | 0.8 ms |
| p95 | 1,795 ms | 1.4 ms |
| p50, one user at a time | 28 ms | 0.3 ms |

- `history_id` is in the index so the entries are already in order. An index on `product_id` alone was nearly as fast and smaller (about 9 MB instead of 50 MB), but it has to sort.
- Each new history entry takes slightly longer to save. Receiving and correcting stock showed no clear difference.
- For a product with over 100,000 entries in a row, PostgreSQL ignored the index and took about 6 ms. That's well within the target, so we left it.

## How it was measured

Run `./scripts/measure.sh`. It takes about 2 minutes and uses its own temporary copy of everything.

- 10,000 products and 1,010,000 history entries, about 100 per product.
- Each request picks a random product, so this doesn't show what happens when everyone wants the same one.
- Each action ran for 10 seconds, after a 10-second warm-up. Each result is from a single run.
- "As fast as possible" means 50 users each send their next request as soon as the last one is answered.

## How to read the numbers

The service, the database and the load test shared one laptop (Apple M4 Pro, 12 CPUs and 8 GB for Docker), with no real network in between. Use the numbers to compare before and after a change on the same machine. They don't predict production speed.
