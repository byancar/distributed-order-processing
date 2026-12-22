# Distributed Order Processing

A distributed order processing system for logistics, covering order acceptance, warehouse inventory reservation and shipment dispatch with an orchestrated Saga.

[Project documentation](https://byancar.github.io/distributed-order-processing/) · [Releases](https://github.com/byancar/distributed-order-processing/releases)

## Implemented features

- Three Java 25 / Spring Boot 3.5 microservices and a persistent carrier simulator.
- Kafka 4.0 for asynchronous commands and events, PostgreSQL 17 for service-owned data, and Redis 7.4 for status caching.
- Transactional Outbox, durable idempotency, atomic stock reservations and Saga compensation.
- Retry with exponential backoff and jitter, Dead Letter Queues (DLQ), and carrier reconciliation after uncertain responses.
- Flyway migrations, OpenTelemetry traces, Jaeger and Prometheus metrics.
- JWT bearer authentication and interactive Swagger/OpenAPI documentation.
- Gradle multi-project build with a pinned Wrapper, JUnit, Testcontainers, k6, GitHub Actions CI and Docker/Makefile tooling.

## Minimum requirements

| Resource | Estimated minimum for local development | Recommended |
| --- | --- | --- |
| CPU available to Docker | 4 logical cores | 8+ logical cores |
| RAM available to Docker | 8 GB | 12–16 GB for integration and load tests |
| Free disk space for Docker | 30 GB | 50 GB for build cache, images and test data |
| Platform | 64-bit Linux containers (x86-64 verified) | Linux or Windows with WSL2 |

These are local development sizing estimates. The initial full verification used WSL2 with 16 logical CPUs and approximately 8 GB available to Docker. Performance at the estimated minimum remains unmeasured.

- Docker Engine with the Docker Compose plugin supporting `up --wait`, or Docker Desktop in Linux container mode.
- Git to clone the repository, and internet access for the initial image and dependency downloads.
- Available local ports 8000, 8080–8083, 9090 and 16686.

Docker supplies Java, Gradle, PostgreSQL, Kafka, Redis, k6 and Python. GNU Make and an HTTP client such as curl are optional host tools.

## Quick start

Clone the repository and start the complete environment.

```sh
git clone https://github.com/byancar/distributed-order-processing.git
cd distributed-order-processing
docker compose up --build -d --wait --wait-timeout 240
docker compose ps
```

The first build downloads images and dependencies. Flyway initializes the databases and seeds inventory automatically. Wait until the application services are healthy.

On Windows with Docker Engine in Ubuntu on WSL2, open the Ubuntu terminal and run the commands there. If using Docker Desktop, start it before running Compose.

| Address | Purpose |
| --- | --- |
| http://localhost:8080/orders | Orders API (POST) |
| http://localhost:8080/actuator/health/readiness | Orders readiness |
| http://localhost:8081/inventory | Available stock |
| http://localhost:8082/actuator/health/readiness | Shipping readiness |
| http://localhost:8083 | Carrier simulator |
| http://localhost:8080/swagger-ui.html | Orders Swagger UI |
| http://localhost:8081/swagger-ui.html | Inventory Swagger UI |
| http://localhost:8083/swagger-ui.html | Carrier Swagger UI |
| http://localhost:8000 | Documentation |
| http://localhost:16686 | Jaeger |
| http://localhost:9090 | Prometheus |

Use these commands to inspect logs or stop the environment.

```sh
docker compose logs -f orders inventory shipping
docker compose down
```

Volumes preserve PostgreSQL, Kafka and the JWT signing key between runs. Adding `-v` to `docker compose down` deletes local data, agent sessions and the signing key, invalidating existing tokens.

## Authentication and Swagger

Docker Compose creates a random signing key in the `auth-key` volume when the environment starts.
Generate a developer bearer token from the same Compose project:

```sh
make token
# Docker Compose equivalent
docker compose run --rm -T token
```

Tokens expire after one hour by default. Set `TOKEN_SUBJECT` and `TOKEN_TTL_SECONDS` to customize
the subject and lifetime, for example `TOKEN_TTL_SECONDS=1800 make token`. Copy the token into
Swagger UI's **Authorize** dialog or send it in the `Authorization: Bearer <token>` header.
OpenAPI JSON is available at `/v3/api-docs` on each service. Readiness, metrics and documentation
are accessible for local operations. See [HTTP contracts](docs/contracts.md).

## Submit an order

Run from a Bash or WSL shell.

```sh
TOKEN=$(make token)
curl -i http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: example-001' \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"items":[{"sku":"BOX","quantity":1}],"destination":"DEPOT-4"}'
```

The API returns HTTP 202 with an order ID. Copy that UUID into the variable below and poll the status.

```sh
ORDER_ID='replace-with-returned-uuid'
curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/orders/$ORDER_ID"
```

The order reaches `DISPATCHED` on success, `REJECTED` for insufficient inventory, or `CANCELLED` after carrier refusal and compensation. An unresolved carrier outcome enters `MANUAL_REVIEW` and reconciliation continues automatically. Repeated submissions with the same idempotency key and equivalent payload return the original order ID.

| Scenario | Request |
| --- | --- |
| Successful dispatch | SKU `BOX`, destination `DEPOT-4` |
| Insufficient inventory | SKU `NON_EXISTENT_SKU` |
| Concurrent reservations | SKU `LAST_UNIT` with one seeded unit |
| Compensation | Destination `REFUSE` |
| Carrier timeout recovery | Destination `LOST_RESPONSE` |

Use a fresh idempotency key for each independent scenario.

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

| Module | Responsibility |
| --- | --- |
| `orders/` | REST API, order lifecycle, Saga orchestration and Redis cache |
| `inventory/` | Stock quantities, reservations, consumption and release |
| `shipping/` | Durable dispatch jobs, retries and carrier reconciliation |
| `carrier/` | Simulated carrier with persistent idempotent shipment references |
| `messaging/` | Shared event envelope, outbox relay, consumer deduplication and DLQ configuration |
| `security/` | Shared JWT signing and verification, HTTP security configuration and OpenAPI documentation |

Each application owns its PostgreSQL database and role within the local PostgreSQL instance.
Inside each service, presentation adapters call transactional application services, which coordinate domain rules
and infrastructure repositories. See the [layered architecture](docs/architecture.md#service-layers).

## Build with Gradle

Docker Compose builds all six Java modules using the pinned Gradle Wrapper. For a direct build,
use JDK 21 to run Gradle with a JDK 25 toolchain (see [development](docs/development.md)).

```sh
./gradlew build
```

On Windows use `gradlew.bat build`. The four executable Spring Boot JARs are generated under each
application module's `build/libs/` directory.

## Tests and validation

```sh
docker compose run --rm --build tests
docker compose run --rm smoke
docker compose run --rm -e PROFILE=quick load --summary-export=/results/quick.json
docker compose exec -T postgres sh /reconcile.sh
docker compose run --rm --build docs-check check
```

The integration tests use Testcontainers with access to the local Docker socket. The quick load profile runs five virtual users for 30 seconds. Reports are saved under `performance/results/`. The following command runs the ten-minute normal-load profile.

```sh
docker compose run --rm -e PROFILE=normal load --summary-export=/results/summary.json
```

Make equivalents include `make up`, `make test`, `make test-smoke`, `make test-load`, `make audit` and `make docs-check`. Run `make help` for all commands.

### Initial validation

| Check | Result |
| --- | --- |
| Unit and Testcontainers tests | Passed |
| Smoke test | 22/22 checks passed |
| Quick k6 profile | 199 orders, zero HTTP failures, 776 ms end-to-end p95 |
| Kafka, Redis and carrier interruption drills | Recovered successfully |
| Post-test database audit | 206 orders reconciled, stock conserved |

Results are from the initial local WSL2 run. See the [testing strategy](docs/testing.md) for workload profiles and performance targets.

## Documentation

- [Releases](https://github.com/byancar/distributed-order-processing/releases) and [changelog](CHANGELOG.md)
- [Architecture and Saga](docs/architecture.md)
- [Concurrency and failure recovery](docs/reliability.md)
- [API and event contracts](docs/contracts.md)
- [Tests and performance](docs/testing.md)
- [Observability and operations](docs/operations.md)
- [Docker and documentation maintenance](docs/development.md)
- [Architecture decision records](docs/decisions/)

The demo uses a single warehouse, simulated carrier, local database credentials and shared-key JWT authentication.
