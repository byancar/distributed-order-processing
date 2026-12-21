# Diagnosing delayed orders

Propagate OpenTelemetry trace context through HTTP and Kafka. Include order ID, correlation ID and Saga step in structured logs. Keep high-cardinality IDs out of metric labels.

Compare oldest pending step to outbox age and consumer lag. Rising outbox age points to publication. Lag with a current outbox suggests slow consumers. Inspect connection pool saturation, reservation conflicts, JVM heap and GC pauses alongside retry rate and DLQ depth. Follow [recovery steps](../reliability/failure-recovery.md).
