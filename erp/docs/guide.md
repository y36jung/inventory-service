# Guide for engineers

How this codebase is organised, and the rules to follow when changing it. These apply to coding agents too.

- To run the service and its tests, see the [README](../README.md).
- For why it's built this way, see the [Ticket 0 design](ticket-0-design.md).
- For what other teams rely on, see the [API docs](api.md).

## Where things are

Code is grouped by feature, in `src/main/java/com/example/erp`:

| Package | What it does |
|---|---|
| `product` | Creates, renames and looks up products |
| `stock` | Everything that reads or changes stock and its history |
| `common` | The error format and small shared helpers |

A request passes through the same kinds of class in each feature:

```
StockController    reads the request
  StockService     opens the transaction and does the work
    StockRules       checks the values
    StockRepository  talks to the database
```

`ApiExceptionHandler` turns anything that's thrown into an error response.

To learn the codebase, start with `StockService.receive` and `StockService.correct`. They hold most of the important logic.

## Rules

**Changing stock**

1. Only `StockService` changes stock. Every change saves a history entry in the same transaction. The database doesn't enforce this, so reviews and tests have to.
2. Lock the stock row with `findAndLock` before reading a count you're about to change.
3. Never edit or delete a history entry. Fix a mistake by adding a new one.
4. Keep slow work, such as calling another service, out of the transaction. The lock is held until it ends.

**Saving data**

1. Check every value before changing an object. JPA saves changes to loaded objects even if you never call `save()`.
2. Reject a request by throwing an `ApiException`, never by returning an error. Throwing is what undoes the changes.
3. Call `save()` anyway, so readers can see what's saved.
4. Put `@Transactional` on methods called from another class. Spring ignores it when a method calls another one in its own class.

**Changing the API**

Other teams depend on it. Adding a response field or an optional request field is safe. Removing or renaming a field or error code, or requiring a new request field, breaks their apps.

The [API docs](api.md) are written by hand, so update them in the same pull request. They also explain things a generator can't work out from the code, like when to reuse a request key. If the API grows a lot, switch to generated docs.

## Common changes

**Add a database rule or column**

1. Add a new migration, such as `V3__add_product_barcode.sql`. Never edit one that has already run.
2. If `user_app` needs access to a new table, grant it in the migration.
3. Check the rule in the code too, with its own error code. Otherwise, users get a general "something went wrong" for a mistake they could fix.
4. Test it, and add it to `scripts/check-db.sh`.

**Add an endpoint**

1. Add it to the controller, and put the work in the service.
2. Return a response record, never a database class like `Stock`.
3. Test it through the API, with one test for success and one for each way it can fail.

## Tests

Extend `IntegrationTest` to call the real API against a temporary PostgreSQL database.

- All tests share one database, so use a different SKU and request key in each test.
- If a method saves more than one thing, test that a failure undoes all of it. See `StockRollbackTest`.
- If two requests could clash, test them at the same moment with `RunTogether`.

## Before you open a pull request

For every change that saves data, ask:

1. What if it fails halfway?
2. What if two people do it at once?
3. What enforces the rule: the code, the database or both?
