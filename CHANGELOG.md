# Changelog

## 0.2.0

- Organize Orders, Inventory, Shipping and Carrier into presentation, application, domain and infrastructure layers, with dedicated SQL repositories and shared messaging.
- Protect business HTTP routes with signed, expiring JWTs. Generate local tokens using make token, and use Swagger UI to explore and authorize API requests.
- Authenticate Shipping's carrier reconciliation requests and retain idempotent order submission and Saga compensation.
- Migrate the six-module build to Gradle 8.14.8 with a verified Wrapper and Java 25 toolchain. Update Docker builds, CI and release validation.
- Publish architecture and development documentation with GitHub Pages, including the API authentication and Gradle decisions.
- Extend automated coverage to JWT validation, Swagger availability and authenticated HTTP flows.

HTTP clients must include an Authorization: Bearer token when calling business endpoints. Docker Compose initializes the local signing key, and the token command issues a developer token with a one-hour default lifetime.

## 0.1.1

- Reuse the container image verified by CI in the release workflow, avoiding a second build.
- Attach a portable Docker image archive and SHA-256 checksums to each release. Continue publication if GHCR access fails.
- Configure GitHub Linguist to identify Java application code and exclude auxiliary tooling from the language breakdown.

## 0.1.0

First functional release of the warehouse dispatch system.

- Order acceptance, status queries and Kafka-driven Saga coordination.
- Atomic inventory reservations, consumption and compensating releases.
- Persistent carrier simulator, idempotent dispatch and reconciliation of uncertain outcomes.
- PostgreSQL-backed outbox and message deduplication, Redis cache, retries and dead letter queues.
- Docker Compose environment, OpenTelemetry, Jaeger and Prometheus.
- Unit and Testcontainers tests, k6 smoke and load profiles, database reconciliation and CI.
- English documentation, architecture diagrams, decision records and agent tooling.

The initial verification passed the integration suite, 22 smoke checks and a short five-user load run. The demo uses local credentials, one warehouse and a simulated carrier.
