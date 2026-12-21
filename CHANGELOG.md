# Changelog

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
