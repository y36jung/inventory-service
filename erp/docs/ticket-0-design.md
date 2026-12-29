# Ticket 0 design: inventory service

Status: approved on 2026-12-29.

## Problem

The spreadsheet lets anyone overwrite a stock count without recording who did it or why. It also gives other teams no stable API and no errors their code can read.

## Scope

- **In:** create and update products; see, receive and correct stock; view stock history.
- **Out:** orders, shipping, payments, login and permissions, deleting products.
- **Assumption:** one stock count per product, with no separate warehouses or locations.

## Architecture

```
Scanner app ─┐
             ├─> Inventory service ─> PostgreSQL
Storefront ──┘
```

One service and one database. At 10k products, nothing more is justified until measurements say so.

## Tables

| Table | Fields |
|---|---|
| `products` | `product_id` (primary key), `sku` (unique), `name`, `created_at`, `updated_at` |
| `stock` | `product_id` (primary key, foreign key to products), `stock_count` (0 or more), `version`, `last_updated` |
| `stock_history` | `history_id` (primary key), `product_id` (foreign key), `movement_type`, `quantity_change`, `resulting_count`, `reason`, `changed_by`, `created_at`, `request_key` (unique, receipts only) |

- Movement types: `PRODUCT_CREATED`, `RECEIVED`, `CORRECTED`.
- A SKU can only contain capital letters, numbers and dashes, so it's safe to use in a URL. The service converts SKUs to capitals when creating or looking up a product, so `hammer-01` and `HAMMER-01` are the same product. The database rejects lowercase as a safety net.
- Every history field is required, except `request_key`, which only receipts have. For creation, the service fills in the reason. For receipts, it uses "Received stock" if none is sent.
- `reason` is limited to 500 characters.
- Mistakes are fixed with a new entry. Existing entries are never changed.
- History has an index on `(product_id, history_id)`, so finding one product's entries doesn't mean reading everyone else's. The cost is slightly slower inserts. See the [measurements](performance.md).

## Endpoints

Every write needs an `X-User-Id` header.

| Action | Request | Success response |
|---|---|---|
| Create product | `POST /v1/products` with `sku`, `name` | 201: the product |
| Update product | `PUT /v1/products/{id}` with `name` | 200: the product |
| See stock by ID | `GET /v1/products/{id}/stock` | 200: `productId`, `stockCount`, `version`, `lastUpdated` |
| See stock by SKU | `GET /v1/products/by-sku/{sku}/stock` | 200: same as see stock by ID |
| Receive stock | `POST /v1/products/{id}/receipts` with `quantity`, `requestKey`, optional `reason` | 200: same as see stock |
| Correct stock | `POST /v1/products/{id}/corrections` with `newCount`, `reason`, `version` | 200: same as see stock |
| View history | `GET /v1/products/{id}/stock-history?page=0&size=50` | 200: entries, newest first |

Creating a product starts its stock at 0. Updating a product never touches stock.

Staff scan a SKU, and the response gives the app the `productId` for later requests. Both see stock endpoints share the same code. This assumes the scanner reads SKUs, which needs confirming with the scanner team.

## Errors

Every failure has the same shape. Apps read `code`; `message` is for people and may change.

```json
{
  "code": "STOCK_VERSION_CONFLICT",
  "message": "The stock count changed after you loaded it.",
  "field": "version"
}
```

| Correction failure | Status | Code | What staff should do |
|---|---|---|---|
| Count changed since the page loaded, including simultaneous edits | 409 | `STOCK_VERSION_CONFLICT` | Reload and check again |
| Product doesn't exist | 404 | `PRODUCT_NOT_FOUND` | Check the scanned code |
| Count is missing, negative or not a whole number | 400 | `INVALID_COUNT` | Fix the count |
| Reason is missing or blank | 400 | `REASON_REQUIRED` | Enter a reason |
| Reason is over 500 characters | 400 | `REASON_TOO_LONG` | Shorten the reason |
| Version is missing | 400 | `VERSION_REQUIRED` | Nothing: this is a bug in the app |
| User ID is missing | 400 | `USER_ID_REQUIRED` | Nothing: this is a bug in the app |

The other endpoints reuse these and add `INVALID_QUANTITY` (must be 1 to 1,000,000), `INVALID_PRODUCT`, `REQUEST_KEY_REQUIRED`, `SKU_ALREADY_EXISTS` (409) and `REQUEST_KEY_REUSED` (409). Unexpected failures return 500 with `INTERNAL_ERROR` and no internal details.

## Stock changes

- **All or nothing:** the stock change and its history entry share one transaction. Creating a product saves the product, stock row and history entry together.
- **Receiving:** the service locks that product's stock row, so simultaneous receipts wait their turn and all succeed.
- **Repeated receipts:** the app creates one unique `requestKey` per delivery and sends the same key on every retry. The key is saved with the history entry, and the database's unique rule stops it being saved twice.
  - A repeat changes nothing and returns success with the current stock.
  - The same key with a different product or quantity is rejected with `REQUEST_KEY_REUSED`.
  - If two products use the same key at the same moment, the database refuses one, and it gets `INTERNAL_ERROR`. This is too rare to handle separately, and the stock stays correct.
- **Correcting:** the client sends back the version it saw. The service rejects the correction if the version has changed, including during the request.
- Every stock change, including a receipt, increases the version.
- A correction that matches the current count is still saved, with a change of 0. Staff can use this to add a note they missed.
- If two people rename a product at the same time, the last save wins. Names don't affect stock or its history.

**Rejected alternatives**

- *Lock the row while someone has the page open:* one person walking away would block everyone else.
- *Last save wins for stock counts:* silently overwrites counts, which is the original complaint.
- *A database trigger that forces every stock change to have a history entry:* stricter, but it hides logic from engineers. Our code and tests enforce this instead. Reconsider if anything other than this service starts changing stock.

The cost of checking versions is that staff sometimes have to reload and retry a correction.

## Database access and setup

| Table | `user_app` can |
|---|---|
| `products`, `stock` | read, add, update |
| `stock_history` | read, add |

- `admin` owns the tables and runs migrations. The service only ever gets the `user_app` login.
- `docker compose up` starts PostgreSQL, runs the migrations in their own container, then starts the service once they succeed.
- Compose has local-only default passwords. In production, values come from the PaaS dashboard, and only the migration step gets the admin password.
- Migrations are the source of truth for the schema. The ORM never creates or changes tables.

## API stability

- Adding an endpoint, an optional request field or a response field is safe.
- Removing or renaming a field, changing its type or meaning, or adding a required request field is breaking.
- To rename a field, return both names with the same value, announce a removal date, and remove the old name once each team confirms it has switched.

## Technology and structure

- **Java 17 and Spring Boot.**
- **PostgreSQL:** it has the transactions, row locks and rules we need, and a failed migration can usually be rolled back completely. MySQL would also work, but it can leave a failed migration half applied.
- **Spring Data JPA:** the most common choice in Spring teams, so new engineers are likely to know it. Spring Data JDBC is more explicit but less widely known.
- **Flyway:** migrations are plain SQL files. Liquibase has more features, but we don't need them.
- **Packages:** grouped by feature: `product`, `stock` and `common` (errors). Only the `stock` package writes to the stock and history tables.

**Rules for code that changes data**

JPA saves changes to loaded objects automatically, even without a `save()` call, so:

1. Validate everything before changing an object.
2. Reject a request by throwing an unchecked exception, never by returning an error. Otherwise the change is still saved.
3. Call `save()` anyway, so the intent is easy to see.
4. Flush before returning a stock response, so it contains the new version.

## Tests

Tests go through the API to a temporary PostgreSQL container (Testcontainers), built with the same migrations and using `user_app`. Each run gets a new database, so a crash leaves nothing to clean up.

- One test per success case and per failure rule.
- **Rollback:** make the history save fail, then check that the stock count is unchanged.
- **Two receipts of 5 at once, starting at 10:** both succeed, the count is 20, and there are two new history entries.
- **The same receipt sent twice, one after the other and at the same time:** the stock goes up once, and there is one new history entry.
- **Two corrections at once with the same version:** one succeeds, one gets `STOCK_VERSION_CONFLICT`, and there is one new history entry.
- **Permissions:** `user_app` can't update or delete history.

## Performance baseline

- Load test with k6 against 10k products and 1M history entries.
- Measure see stock, receive, correct and view history separately, then a mix of 90% reads, 8% receipts and 2% corrections.
- Record throughput and p95. Target: 500 requests/second with p95 under 200 ms.

## Build steps

1. Docker Compose, PostgreSQL, migrations and database roles.
2. Service skeleton, test setup and error format.
3. Create and update products.
4. See and receive stock, with rollback and race tests.
5. Correct stock, with version checks and race tests.
6. View stock history.
7. API docs and a short guide for new engineers.
8. Performance baseline.
