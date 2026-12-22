# Operations

- Jaeger at http://localhost:16686 shows HTTP, Kafka and JDBC spans. Trace context persists with the outbox and shipping jobs.
- Prometheus at http://localhost:9090 scrapes Actuator metrics. Inspect outbox_pending, outbox_oldest_seconds, messaging_failures_total, messaging_dead_letters_total and inventory_rejected_total.

```sh
docker compose ps
docker compose logs -f orders inventory shipping
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh \
  --bootstrap-server kafka:9092 --all-groups --describe
```

Stop Kafka, submit an order and restart Kafka to exercise outbox recovery. Stop and restart the carrier to exercise reconciliation. Stop Redis to exercise PostgreSQL fallback. Follow [recovery](reliability.md) for DLQ replay.

HTTP business routes require JWT authentication. Generate another token with `make token` after
expiration. The `auth-key` volume persists the local signing key. Treat the volume as a secret.
Any key replacement requires restarting the applications together and invalidates outstanding tokens.
Swagger and health/metrics endpoints support local discovery and monitoring.

Local endpoints bind to localhost. The demo uses isolated database owners, development passwords and single-node infrastructure. Production requires access controls, encryption, replication, backup and retention policies. Receipts and outbox history currently remain indefinitely.
