# Distributed Order Processing

An event-driven logistics system that handles order acceptance, warehouse inventory reservation and shipment dispatch using an orchestrated Saga.

Java 25 · Spring Boot · Kafka · PostgreSQL · Redis · Docker Compose

[Get started](#quick-start){ .md-button .md-button--primary }
[View source on GitHub](https://github.com/byancar/distributed-order-processing){ .md-button }

## System design

- Transactional outbox, durable idempotency and Saga compensation for consistency.
- Atomic stock reservations and ordered database locks for concurrency.
- Retries with backoff, dead letter queues and carrier reconciliation for recovery.
- OpenTelemetry, Jaeger and Prometheus for observability.
- JWT bearer authentication and interactive OpenAPI documentation.
- Gradle Wrapper, JUnit, Testcontainers, k6 smoke and load tests, and GitHub Actions for verification.

## Quick start

Use Docker with Linux containers, at least 4 logical CPU cores, 8 GB of RAM available to Docker and 30 GB of free disk space. See the [README](https://github.com/byancar/distributed-order-processing#minimum-requirements) for full requirements.

```sh
git clone https://github.com/byancar/distributed-order-processing.git
cd distributed-order-processing
docker compose up --build -d --wait --wait-timeout 240
```

The order API is available at `http://localhost:8080`. Obtain a JWT with `make token` or `docker compose run --rm -T token`, and authorize Swagger UI at `http://localhost:8080/swagger-ui.html`. Run the smoke test to exercise the order lifecycle.

```sh
docker compose run --rm smoke
```

See the [README](https://github.com/byancar/distributed-order-processing#submit-an-order) for request examples and [releases](https://github.com/byancar/distributed-order-processing/releases) for downloadable artifacts.

## Documentation

- [Architecture](architecture.md)
- [Concurrency, consistency and recovery](reliability.md)
- [HTTP and Kafka contracts](contracts.md)
- [Testing and performance](testing.md)
- [Observability and operations](operations.md)
- [Docker and documentation maintenance](development.md)
