# Ticket 1 design: placing orders

Status: approved on 2027-01-01.

## Goal

Design an order processing system that returns success if an order is successful, and fails it otherwise. Customers find out when they order, not after.

An order can contain several products, each with a quantity. If any product doesn't have enough stock, the whole order is rejected.

The system should satisfy:

1. Whole orders only
2. No overselling
3. No wrong rejections
4. Stock is never negative
5. Safe when something fails partway
6. A true answer, straight away

## The problem to prevent

1. **Concurrent transactions can lead to false answers.** Say the count is 3, and A and B each want 2 at the same time. A reads 3 and checks its other products. While A is checking, B reads 3 as well, completes before A, and updates the count to 1. A doesn't check again, so it thinks its order is valid when it isn't.
2. **Connections can hang partway.** A transaction that ends midway could leave a partially completed order.

## Approach: one by one

Process each order one by one, by pessimistically locking rows during each order. Locks are released only after the entire order is processed, or when a stock count is insufficient for the order.

The endpoint should, in one transaction:

1. Validate the request.
2. Go through the products in ascending product ID order. Lock each one's stock, read it, and check there's enough. Stop and fail the order at the first product that's short, so a rejected order doesn't lock the rest.
3. Update the stock counts.
4. Save the stock movement history and the order.

Look for the request key after getting the first lock and before checking any stock. Otherwise, a repeat of an accepted order could be rejected because the stock has since run out.

The locks are released when the transaction ends, and then the success response is sent. If anything fails midway, all writes roll back and the locks are released.

**Locking rule:** every order locks its products in ascending product ID order. Otherwise, one order locking A then B and another locking B then A can deadlock. Postgres can break a deadlock, but doing so can wrongly reject a valid order.

## Assumptions

- The recorded stock count is accurate. A wrong count is a data integrity issue, separate from how orders are processed. We'll revisit this if it becomes a problem for orders.
- Orders for the most popular products cap at 500 simultaneous orders, in the busiest period.
- Very large orders are unlikely, so there's no limit on products per order. One could slow other orders down, but can't make data wrong. We'll add a limit if it becomes an issue.

## Tables

`orders`: one row per order

| Field | Why |
|---|---|
| `order_id` | Tracks each order, since different orders may ask for the same products |
| `user_id` | Who requested the order, from the `X-User-Id` header, so we can look it up if a customer asks |
| `created_at` | When the order was submitted and confirmed by the service |
| `request_key` | Recognises a repeat of the same order. Unique, so the database refuses to save an order twice |

`order_items`: one row per product in an order

| Field | Why |
|---|---|
| `order_id` | Which order this product belongs to |
| `product_id` | What was ordered |
| `quantity` | How many |

Rejected orders aren't saved.

There's no `status` column yet. It's easy to add if we build shipping.

`stock_history` changes: a new movement type, `ORDERED`, and an `order_id` column that is filled in only for `ORDERED` entries. `request_key` stays for receipts only, because an order's key is already in `orders`.

## Endpoint

| Action | Request | Success response |
|---|---|---|
| Place order | `POST /v1/orders` with `order`, `requestKey`, and the `X-User-Id` header | 201: `orderId`, `userId`, `order` |

| Failure | Status | Code |
|---|---|---|
| Insufficient stock | 409 | `INSUFFICIENT_COUNT` |
| Invalid quantity: not a whole number from 1 to 1,000,000 | 400 | `INVALID_QUANTITY` |
| Product doesn't exist | 404 | `PRODUCT_NOT_FOUND` |
| Invalid order format | 400 | `INVALID_ORDER_FORMAT` |
| Same product listed more than once | 400 | `DUPLICATE_PRODUCT_ORDER` |
| Request key is missing | 400 | `REQUEST_KEY_REQUIRED` |
| Request key was already used for a different order | 409 | `REQUEST_KEY_REUSED` |

`order` is a list with one entry per product:

```json
[
  { "productId": 12, "quantity": 2 },
  { "productId": 45, "quantity": 1 }
]
```

An order must combine the count for each product into one entry. We reject it otherwise. A list keeps duplicates visible. In an object keyed by product ID, a repeated product would be silently dropped.

When a failure involves a product, the error includes a `productId` field, so other teams don't have to parse the message. It names only the first product with the problem, because checking them all would mean locking more rows.

Unexpected failures, such as a connection hanging midway, use the service's existing 500 `INTERNAL_ERROR`.

## What could fail

- **Concurrent transactions that read or update the same row:** handled by pessimistic locks.
- **Deadlocks:** handled by the locking rule.
- **Connections that hang partway:** `@Transactional` makes the order all or nothing. The request returns an error, which is acceptable.
- **Repeated requests after a connection hangs:** a duplicate of the order could be stored. The caller creates a request key (an idempotency key) for each order and sends the same key on every retry. We store it with the order and check it on every request. A new key is a new order. If the key already exists with the same order, we return the success response and write nothing. If the order is different, we reject it with `REQUEST_KEY_REUSED`.
- **Slower requests during a burst:** 500 orders at once slow every other request to about 150 ms. We accept this for now because it's under the 200 ms threshold, and will fix it if it becomes a blocker.

## Rejected alternative: batching

Collect orders for a set interval, then lock the stock once and process them together.

- It's unclear how to manage multiple batches after a failure, or what the batching strategy is once the connection is back. With one by one, a failure just requires a retry.
- It's more complicated to implement.
- Its main upside is potential speed, and that isn't measured.

Reconsider it if one by one reaches a limit in speed.

## How we'll prove it works

- Tests for each of the six criteria.
- **Deadlock:** orders for the same products in opposite orders, at the same time, all get a proper answer. Fails without the sorting.
- **Repeated order:** the same order sent twice is saved once. Fails without the request key check.
- **Reused key:** the same key with a different order is rejected. Fails without comparing the orders.
- **Rollback:** make an order fail partway on purpose, then check that nothing was saved. Fails without `@Transactional`.
- A stress test of 500 concurrent requests on this endpoint. The threshold is 200 ms, with up to 500 ms allowed for a popular product.

Measured so far, using the existing receive stock endpoint as a stand-in for orders:

| Traffic on one product | p95 |
|---|---|
| 500 at the same moment | 167–242 ms |
| 500 per second | 1.7 ms |

## Build steps

Each step comes with its own tests, and adds the failure responses it needs.

1. Create the `orders` and `order_items` tables, and update `stock_history`. Test the database rules.
2. Process a single order. Test success, each way it can be rejected, and that a failure partway saves nothing.
3. Handle repeated orders. Test the same order sent twice, and a reused key with a different order.
4. Handle many orders at once. Test 500 orders for 100 units, and orders for the same products in opposite orders.
5. Update the API docs.
6. Performance test against the baseline and the threshold set.
