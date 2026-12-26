# ERP Service Tickets

Work through these one at a time, in order. Try not to read ahead: each ticket is meant to arrive as a surprise, the way real problems do.

---

## Ticket 0: Replace the inventory spreadsheet

**Situation**
You've joined a mid-sized hardware distributor as its first backend engineer. Inventory lives in a shared spreadsheet. Two teams are about to build on top of your service: the warehouse team's scanner app, and a storefront launching next quarter.

**What people are reporting**
- *Warehouse lead:* "Someone overwrote a stock count last week and nobody knows who or why."
- *Scanner app team:* "When something fails, we need to know exactly why, in a form our app can read, so we can show the right message to staff."
- *Engineering manager:* "Two more engineers join in a month. They need to understand the codebase quickly and change it without breaking things."
- *Storefront team:* "We'll build against your API soon. Please don't change it under us."

**Constraints**
- The database setup must be reproducible: a new engineer gets an identical schema on their laptop with one command.
- Every stock change must be explainable later.

**Acceptance criteria**
- Staff can create and update products, see current stock, record received stock, and correct stock counts.
- Failures return consistent, machine-readable errors.
- Automated tests run against the same kind of database as production.
- A baseline performance number (throughput and p95) is recorded for later tickets.

---

## Ticket 1: "My order was cancelled, but you told me it was in stock"

**Situation**
The storefront is live, and customers can now place orders. An order can contain several products.

**What people are reporting**
- *Customer support:* "During yesterday's promo, we accepted 137 orders for a drill we only had 100 of. We had to cancel 37 and apologize."
- *Warehouse lead:* "The system showed negative stock for that drill. That should be impossible."
- *A customer:* "Half my order shipped and the other half was cancelled. I'd rather have had all or nothing."

**Evidence**
- Logs show many orders reading the drill's stock as `1` within the same few milliseconds, and each of them being accepted.
- It never happens during quiet hours. It only happens during busy periods.

**Acceptance criteria**
- An order either fully succeeds or fully fails. No partial orders.
- A test firing 500 simultaneous orders at a product with 100 units accepts exactly 100 and rejects the rest.
- Stock is never negative.
- You report throughput for the hot product, and justify why your approach is the right trade-off at this load.

---

## Ticket 2: "I was charged for two orders"

**Situation**
The scanner app and the storefront's mobile site both retry automatically when a request times out.

**What people are reporting**
- *Customer support:* "Several customers have two identical orders placed seconds apart. They only clicked once."
- *Scanner app team:* "Our app retries when the network drops. Sometimes stock gets received twice."

**Evidence**
- Logs show the same request body arriving twice, 2–5 seconds apart, right after a gateway timeout.
- The first request had actually succeeded. The client just never got the response.

**Acceptance criteria**
- A retried request never creates a second order or a second stock change.
- A retry gets the same response the original request got.
- This holds even if the retry arrives while the original is still being processed.
- A load test with forced retries produces zero duplicates.

---

## Ticket 3: "The order history page takes forever"

**Situation**
A year has passed. There are now 100k customers, 10k products and about 1M orders.

**What people are reporting**
- *Large business customer:* "Our order history page takes 8 seconds to load."
- *Storefront team:* "Product search is fine on page 1, but by page 500 it times out."
- *Ops:* "Database CPU sits at 90% during business hours."

**Evidence**
- For one order-history request, the logs show 1 query to fetch the orders, then 1 more query per order to fetch its lines.
- The slow queries all scan far more rows than they return.

**Acceptance criteria**
- Seed the database to the scale above.
- The slowest endpoint becomes at least 10× faster.
- Every fix is backed by evidence: query plans and timings, before and after.
- Deep pages are as fast as the first page.

---

## Ticket 4: "The database can't keep up with the homepage"

**Situation**
The storefront's homepage and product pages are growing fast.

**What people are reporting**
- *Ops:* "At peak, the database is close to its limit, and 95% of reads are for the same 200 products."
- *Product manager:* "Product details only change a few times a day. Price changes must show up within a minute, though."
- *Customer support:* "A customer saw 'in stock', went to checkout, and was told it was sold out. They were angry."

**Evidence**
- Product detail reads outnumber writes about 1000 to 1.
- The same product is requested thousands of times per minute at peak.

**Acceptance criteria**
- Database read load for product pages drops substantially (show the numbers).
- Price changes are visible within 1 minute.
- Checkout never makes decisions based on outdated stock.
- You can explain what happens when many requests ask for the same product at the exact moment its cached data expires.

---

## Ticket 5: "Checkout is slow, and sometimes fails for no reason"

**Situation**
After an order is placed, the system now also sends a confirmation email, writes an audit record, and updates sales analytics.

**What people are reporting**
- *Storefront team:* "Checkout p95 is 1.8 seconds."
- *Ops:* "Last Tuesday the email provider was down for 20 minutes. During that time, every order failed."
- *Finance:* "We can't have an order without its audit record, or an audit record without its order."

**Evidence**
- Most of checkout's time is spent waiting on the email provider and the analytics service.
- None of those three side effects needs to happen before the customer sees "order placed".

**Acceptance criteria**
- Orders succeed even when the email provider is down. The emails go out once it recovers.
- No confirmation, audit record or analytics event is ever lost, even if a process crashes at any point.
- A side effect that runs twice by accident causes no harm.
- Checkout p95 drops substantially (show before/after).

---

## Ticket 6: "Black Friday"

**Situation**
Marketing is planning a 1-hour flash sale on 5 products, expecting about 10× normal traffic.

**What people are reporting**
- *Ops:* "In load tests, a single app instance maxes out well below the expected traffic."
- *Ops:* "During the last promo, one bot sent 5,000 requests per second and slowed the site down for everyone."
- *Engineering manager:* "During the last incident, nobody could tell what was going on until it was over."

**Evidence**
- App CPU hits 100% on one instance while the database still has spare capacity.
- Some data is currently held in the app's memory.

**Acceptance criteria**
- The service runs as 3 identical instances behind a load balancer, and behaves exactly the same as with 1.
- No single client can degrade the service for everyone else.
- When the system is overloaded, clients get a clear, fast response instead of hanging.
- A dashboard shows throughput, latency and errors live during the spike test.
- The flash-sale spike test passes with zero oversells.
