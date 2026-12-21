# Integration and resilience

Use Testcontainers with PostgreSQL, Kafka and Redis. Start each test with known inventory and a scripted carrier. Poll durable outcomes with a bounded deadline.

Stop Kafka after order commit and verify eventual publication after restart. Kill a consumer after commit before offset acknowledgement and assert one reservation. Drop the carrier response after acceptance and verify lookup prevents resubmission. Stop Redis and verify order lookup still succeeds.
