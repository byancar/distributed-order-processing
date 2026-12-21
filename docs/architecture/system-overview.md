# Proposed architecture

```mermaid
flowchart LR
    Client -->|HTTP| Orders
    k6 --> Orders
    Orders --> Redis
    Orders --> O[(Orders DB)]
    Orders <--> Kafka
    Kafka <--> Inventory
    Kafka <--> Shipping
    Inventory --> I[(Inventory DB)]
    Shipping --> S[(Shipping DB)]
    Shipping --> Carrier[Carrier simulator]
    Orders -.-> OpenTelemetry
    Inventory -.-> OpenTelemetry
    Shipping -.-> OpenTelemetry
```

Java 25 and Spring Boot services would own separate PostgreSQL databases. Kafka carries decisions between local transactions. The first release ends at confirmed dispatch from one warehouse. Payments, delivery tracking and returns are outside scope.

See [the Saga](saga-orchestration.md) and [service ownership](service-boundaries.md).
