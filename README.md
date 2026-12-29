# Inventory service

[![Tests](https://github.com/y36jung/learnJava/actions/workflows/test.yml/badge.svg?branch=main)](https://github.com/y36jung/learnJava/actions/workflows/test.yml)

A Spring Boot and PostgreSQL service that replaces a shared inventory spreadsheet. It keeps stock counts correct when several people change them at once, and records who made every change and why.

This is a learning project built around simulated work tickets. The company and its teams are made up.

```mermaid
flowchart LR
    A[Scanner app] --> S[Inventory service]
    B[Storefront] --> S
    S --> D[(PostgreSQL)]
```

The scanner app and storefront are the imagined clients. This repo contains the service and its database.

## What it handles

| Problem | Solution |
|---|---|
| Two deliveries arrive at the same moment | A row lock makes them wait their turn, so both count |
| The network drops and the app sends a delivery again | A unique key per delivery means it's counted once |
| Someone corrects a count they loaded a while ago | A version check rejects it if the stock has changed since |
| Someone asks who changed a count, and why | Every change saves a history entry in the same transaction, and the service's database login can't edit or delete entries |

## Performance

Tested with 10,000 products and 1 million history entries, at 500 requests per second. The first run showed that viewing a product's history was slow, because PostgreSQL read nearly the whole table. A composite index fixed it:

| View history | Before | After |
|---|---|---|
| Requests/second answered | under 300 | 500 |
| p95 response time | 1,795 ms | 1.4 ms |

These are single runs on one laptop, so they show the effect of the change, not production speed. See the [full results and method](erp/docs/performance.md).

## Run it

You need Docker.

```
cd erp
docker compose up --build
```

The service starts at http://localhost:8080. The [ERP README](erp/README.md) covers tests and other commands.

## Find your way around

- [Design](erp/docs/ticket-0-design.md): the decisions, trade-offs and rejected alternatives
- [API docs](erp/docs/api.md)
- [Guide for engineers](erp/docs/guide.md): how the code is organised
- [Tickets](TICKETS.md): the work, described as symptoms and constraints. Ticket 0 is done, and later tickets build on it.
- [fundamentals/](fundamentals/): an earlier plain-Java inventory exercise, written by hand

## How AI was used

I made the core design decisions, with an AI reviewer questioning them, and reviewed the code step by step. AI wrote most of the code in `erp/` and drafted much of the documentation. My evaluation after each ticket is in [PROGRESS.md](PROGRESS.md).
