# Reliability

## Concurrency and consistency

Inventory sorts SKUs, locks stock rows in that order and checks the entire basket before making conditional updates.

```sql
UPDATE stock SET available = available - :quantity
WHERE sku = :sku AND available >= :quantity;
```

One of two buyers racing for the last unit succeeds. A unique reservation per order prevents duplicate holds. Only HELD reservations can become RELEASED or CONSUMED. Orders uses row locks and version guards for transitions.

Business changes and outgoing messages commit together. The relay locks pending rows, publishes in aggregate order, waits for Kafka acknowledgement and marks each row published. A crash before marking can publish twice. Consumers insert a unique receipt with their effects and commit offsets afterward. Kafka preserves order within a topic partition. Unexpected transitions retry and enter the DLQ if unresolved.

Redis caches status for two seconds, invalidates after commit and falls back to PostgreSQL. A status read can lag durable state. Business transitions always use PostgreSQL.

## Recovery

| Failure | Response |
| --- | --- |
| Repeated HTTP submission | Original ID for equivalent input |
| Broker outage | Retain pending outbox rows |
| Consumer dies after commit | Durable receipt skips repeated effects |
| Transient consumer error | Five retries, exponential backoff and jitter |
| Invalid message or exhausted retries | Topic-specific DLQ |
| Carrier response lost | Lookup by stable reference |
| Carrier unknown after five attempts | MANUAL_REVIEW, retry every 30 seconds |
| Definitive carrier refusal | Release inventory and await confirmation |

Shipping jobs use 30-second leases. Expired jobs can be reclaimed. A stable carrier reference protects overlapping submissions. A lease token fences completion.

### DLQ inspection

```sh
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server kafka:9092 --topic inventory.commands.DLQ \
  --from-beginning --max-messages 1 --property print.key=true
```

Fix the cause, inspect the current Saga state, and republish the original key and body to the source topic using a keyed Kafka producer. Replay one record and verify its durable outcome before continuing. Review changes to malformed payloads before replay. Keep held stock until definitive carrier evidence exists.

```sh
docker compose exec kafka /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server kafka:9092 --topic inventory.commands \
  --property parse.key=true --property 'key.separator=|'
```

Enter the reviewed record as orderId|JSON and exit the producer.
