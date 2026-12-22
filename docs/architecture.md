# Architecture

```mermaid
flowchart LR
    Client -->|HTTP + JWT| Orders
    Orders --> Redis
    Orders --> O[(Orders DB)]
    Orders <--> Kafka
    Kafka <--> Inventory
    Kafka <--> Shipping
    Inventory --> I[(Inventory DB)]
    Shipping --> S[(Shipping DB)]
    Shipping -->|HTTP + service JWT| Carrier[Carrier simulator]
    Carrier --> C[(Carrier DB)]
```

| Service | Owns |
| --- | --- |
| Orders | Client key, request, Saga state and version |
| Inventory | Stock and reservations |
| Shipping | Durable jobs and carrier reconciliation |
| Carrier | Stable shipment references and outcomes |

Each service owns a PostgreSQL database and role. The local databases share one PostgreSQL server.

## Service layers

Each service uses the same package structure under its own base package. The Spring Boot application
class remains at the package root for component discovery.

| Layer | Responsibility | Examples |
| --- | --- | --- |
| Presentation | REST endpoints, Kafka listeners and scheduled entry points | OrderController, OrderEvents, InventoryCommands, ShippingWorker, CarrierController |
| Application | Use cases, Saga orchestration, transaction boundaries, outbox coordination and processing durable jobs | OrderService, InventoryService, ShippingJobs, ShippingProcessor, CarrierService |
| Domain | Business models, validation, lifecycle decisions and retry policy | OrderModels, OrderSaga, InventoryModels, ShippingModels, CarrierModels |
| Infrastructure | JDBC queries and writes, Redis caching, outbound carrier HTTP | OrderRepository, InventoryRepository, ShippingRepository, CarrierRepository, OrderCache, CarrierClient |

```mermaid
flowchart TD
    Presentation --> Application
    Application --> Domain
    Application --> Infrastructure
    Infrastructure --> Domain
    Infrastructure --> PostgreSQL
    Infrastructure --> Redis
    Infrastructure --> CarrierHTTP[Carrier HTTP]
    Application --> Messaging[Shared messaging library]
    Presentation --> Messaging
    Domain -->|Event contract| Messaging
    Infrastructure --> Messaging
```

Domain rules are plain Java and can be exercised without Spring or a database. The shared
`messaging` module provides the event contract, JSON, transactional outbox, deduplication, relay
and Kafka configuration. Repositories participate in the caller's Spring transaction. The application
layer keeps business writes, processed-event receipts and outbox inserts atomic. Inventory acquires
stock locks in SKU order, and shipping performs carrier HTTP calls between the short transactions
that claim and complete or reschedule a job.

See [ADR 011](decisions/011-layered-services.md).

## HTTP security

The shared `security` library supplies Spring Security's stateless JWT resource server and a
Bearer security scheme in OpenAPI. Docker Compose initializes a random signing key in a named
volume. Applications mount the key read-only, and the local token command reads the same key.
Shipping issues a short-lived token for each carrier request. HTTP authentication acts at the
transport boundary before application services run. Kafka message processing and database
transactions use their existing service boundaries.

See [ADR 012](decisions/012-api-authentication.md) and [contracts](contracts.md).

## Saga

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> SHIPMENT_PENDING: InventoryReserved
    PENDING --> REJECTED: InventoryRejected
    SHIPMENT_PENDING --> DISPATCHED: ShipmentDispatched
    SHIPMENT_PENDING --> COMPENSATING: ShipmentRejected
    SHIPMENT_PENDING --> MANUAL_REVIEW: ShipmentUncertain
    MANUAL_REVIEW --> DISPATCHED
    MANUAL_REVIEW --> COMPENSATING
    COMPENSATING --> CANCELLED: InventoryReleased
    DISPATCHED --> [*]
    CANCELLED --> [*]
    REJECTED --> [*]
```

InventoryReserved schedules shipment in the same Orders transaction. Dispatch schedules ConsumeReservation without decrementing availability again. Definitive carrier refusal schedules ReleaseInventory. The order becomes CANCELLED after acknowledgement. MANUAL_REVIEW retains its hold while reconciliation continues.

See [contracts](contracts.md) and [recovery](reliability.md).
