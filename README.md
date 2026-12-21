# Distributed Order Processing

A distributed logistics system for order acceptance, warehouse inventory reservation and shipment dispatch.

**Stack** — Java 25, Spring Boot, Kafka, PostgreSQL, Redis, Flyway, OpenTelemetry, Testcontainers, k6 and Docker Compose.

## Run

Docker Engine with Compose v2 or later and Linux containers is required.

```sh
docker compose up --build -d --wait
```

On Windows with Docker in Ubuntu on WSL, run the commands from the repository directory in Ubuntu.

| Address | Purpose |
| --- | --- |
| http://localhost:8080 | Orders API |
| http://localhost:8081/inventory | Stock |
| http://localhost:8083 | Carrier simulator |
| http://localhost:8000 | Documentation |
| http://localhost:16686 | Jaeger |
| http://localhost:9090 | Prometheus |

## Submit an order

```sh
curl -i http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: example-001' \
  -d '{"items":[{"sku":"BOX","quantity":1}],"destination":"DEPOT-4"}'
```

Returns HTTP 202 and an order ID. Poll `GET /orders/{orderId}` until it reaches DISPATCHED, REJECTED, CANCELLED or MANUAL_REVIEW.

Use destination `REFUSE` for compensation or `LOST_RESPONSE` for carrier reconciliation. Seeded SKU `LAST_UNIT` has one available unit.

## Architecture

```mermaid
flowchart LR
    Client --> Orders
    Orders --> Redis
    Orders --> O[(Orders DB)]
    Orders <--> Kafka
    Kafka <--> Inventory
    Kafka <--> Shipping
    Inventory --> I[(Inventory DB)]
    Shipping --> S[(Shipping DB)]
    Shipping --> Carrier[Carrier simulator]
    Carrier --> C[(Carrier DB)]
```

Orders orchestrates the Saga through Kafka. The transactional outbox and durable consumer receipts protect state changes. Inventory uses ordered row locks and conditional updates. Shipping reconciles uncertain external outcomes before releasing inventory.

## Test

```sh
docker compose run --rm --build tests
docker compose run --rm smoke
docker compose run --rm load --summary-export=/results/summary.json
docker compose exec -T postgres sh /reconcile.sh
docker compose run --rm --build docs-check check
```

Make equivalents are `make test`, `make test-smoke`, `make test-load` and `make docs-check`. Run `make help` for all commands.

Stop using `docker compose down`. Adding `-v` deletes local data and agent sessions as well.

## Documentation

- [Architecture and Saga](docs/architecture.md)
- [Concurrency and failure recovery](docs/reliability.md)
- [API and event contracts](docs/contracts.md)
- [Tests and performance](docs/testing.md)
- [Observability and operations](docs/operations.md)
- [Docker and documentation maintenance](docs/development.md)
- [Architecture decision records](docs/decisions/)

This development environment uses a single warehouse, simulated carrier, unauthenticated API and local database credentials. Performance goals require controlled measurements.
