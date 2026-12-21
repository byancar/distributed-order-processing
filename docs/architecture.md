# Architecture

```mermaid
flowchart LR
    Client -->|HTTP| Orders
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

| Service | Owns |
| --- | --- |
| Orders | Client key, request, Saga state and version |
| Inventory | Stock and reservations |
| Shipping | Durable jobs and carrier reconciliation |
| Carrier | Stable shipment references and outcomes |

Each service owns a PostgreSQL database and role. The local databases share one PostgreSQL server.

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
