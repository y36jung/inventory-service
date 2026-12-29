# ERP service

The Spring Boot ERP service, built through the tickets in [TICKETS.md](../TICKETS.md). See the [Ticket 0 design](docs/ticket-0-design.md) for how it works and why.

## Set up the database

You need Docker. From this folder, run:

```
docker compose up
```

This starts PostgreSQL on port 5433 and applies any new migrations. If the port is taken, choose another: `DB_PORT=5440 docker compose up`.

## Check the database rules

```
./scripts/check-db.sh
```

This uses a temporary database, so your local data isn't touched.

## Change the schema

Add a new file to `db/migration`, such as `V3__add_product_description.sql`. Never edit a migration that has already run, because Flyway will refuse to continue.
