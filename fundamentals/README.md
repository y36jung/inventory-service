# Java Inventory and Order System

A plain-Java inventory and order system, built in six stages to learn Java coming from JavaScript/TypeScript.

I write every line of Java myself. An AI mentor gives hints and reviews but never writes the code.

| Stage | Status |
|---|---|
| 1. Domain model | Done |
| 2. Service interface | Done |
| 3. Custom exceptions | Done |
| 4. Stream-based reports | Next |
| 5. Orders | Planned |
| 6. JUnit tests | Planned |

## Build

Requires JDK 17. From this folder:

```sh
./mvnw clean test
```

There are no tests yet, so this only compiles the code. To compile without Maven:

```sh
javac -d out src/main/java/inventory/*.java
```

Sources are in `src/main/java/inventory/`, in the package `inventory`.

## Stage 1: Domain model

Commit `e668da2`, PR #1.

**Built**
- Records `Product` and `StockMovement`, and the enum `MovementType` (`RECEIVE`, `SHIP`, `ADJUST`).
- `Warehouse`: a name plus a map of stock levels by SKU.

**Design decisions**
- A movement's quantity was a signed change and its type gave the reason, so stock equalled the sum of movements. Stage 2 changed the sign rule.
- New SKUs start at 0, so every stock change can be tracked as a movement.
- `Math.addExact` catches overflow, which is rethrown as `IllegalStateException` with the cause kept.

**Lessons**
- This stage took about 8 review rounds, mostly because I started coding before planning.
- The bugs fell into five groups: missing or empty values, boundaries, invalid combinations, state-dependent cases and missing code paths.

## Stage 2: Service interface

Commit `c218b89`.

**Built**
- `InventoryService`: an interface to add and look up products, ship and receive stock, and read stock levels and history.
- `InMemoryInventoryService`: an implementation using a product map, a stock-level map and a movement-history list.
- `Validation`: a utility class of static checks.
- `Product` now validates its own fields. Prices must be positive, with at most 4 decimal places.

**Design decisions**
- Exceptions follow one question: could this exact call succeed later if state changed?
  - Yes: `IllegalStateException`, such as for an unknown SKU or insufficient stock.
  - No: `IllegalArgumentException`, such as for a blank value or duplicate SKU.
  - Null arguments throw `NullPointerException`.
- Each value validates itself. The service checks only what needs its data.
- Quantities are now positive, and the movement type gives the direction.
- Shipping and receiving finish all checks before any write, so they are atomic.
- Every method is `synchronized`.
- `getHistory` returns an unmodifiable list, and `getProduct` returns an `Optional`.

**Lessons**
- My plan for `addProduct` forgot to update the stock map. For every change, I now ask what else has to change with it.
- I do my own planning and take only the requirements at the start of a stage.

## Stage 3: Custom exceptions

Commit `1417ed2`.

**Built**
- `ProductNotFoundException` and `InsufficientStockException`, now used in the service's SKU and stock checks.

**Design decisions**
- Both extend `IllegalStateException`, so existing `catch` blocks keep working.
- `InsufficientStockException` builds its message from the values it receives, so the two can't disagree.
- `getProduct` and `getHistory` still return empty results for an unknown SKU.

**Java concepts learned**
- Inheritance is transitive: extending `IllegalStateException` also makes an exception unchecked.
- An exception should extend the most specific type that it truly is.
- On JDK 17, `super(...)` must be the first statement in a constructor. Its arguments can use parameters but not `this`.
- A public class must live in a file with exactly its name.
- The `int` range is asymmetric: -2³¹ to 2³¹ − 1.
- Exception messages are for people. Code should read values through getters, not parse the message.

**Verified**
- Receiving 5 and shipping 8 throws `InsufficientStockException`. Stock stays at 5 and the history is unchanged.
- `getStockLevel` throws `ProductNotFoundException` for an unknown SKU.

## Known issues

- `Warehouse` is unused but still tracks stock, so there are two sources of truth.
- `Warehouse` has duplicate helpers, and a `default` branch where an exhaustive switch would do.
- `StockMovement` doesn't validate itself.
- The custom exceptions have no getters.
- `InventoryService` has no Javadoc `@throws` (*Effective Java*, Item 74).
- `InsufficientStockException` takes two adjacent `int` parameters that are easy to swap (*Effective Java*, Item 51).
