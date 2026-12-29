# ERP service

The Spring Boot ERP service, built through the tickets in [TICKETS.md](../TICKETS.md).

- [API docs](docs/api.md): for teams building apps on this service
- [Guide for engineers](docs/guide.md): how the code is organised, and the rules for changing it
- [Ticket 0 design](docs/ticket-0-design.md): what we decided and why

## Run everything

You need Docker. From this folder, run:

```
docker compose up --build
```

This starts PostgreSQL on port 5433, applies any new migrations, then starts the service at http://localhost:8080. If a port is taken, set `DB_PORT` or `SERVICE_PORT`, for example `DB_PORT=5440 docker compose up --build`.

## Run the tests

You need Java 17, and Docker must be running:

```
./mvnw test
```

The tests start their own temporary PostgreSQL, so your local data isn't touched.

## Check the database rules

```
./scripts/check-db.sh
```

This uses a temporary database, so your local data isn't touched.

## Measure performance

```
./scripts/measure.sh
```

This takes about 2 minutes and uses temporary data. The [baseline](docs/performance.md) has the results so far.

## Change the schema

Add a new file to `db/migration`, such as `V3__add_product_description.sql`. Never edit a migration that has already run, because Flyway will refuse to continue.
