# Dispatch Saga

```mermaid
sequenceDiagram
    participant Orders
    participant Inventory
    participant Shipping
    participant Carrier
    Orders->>Inventory: ReserveInventory
    Inventory-->>Orders: InventoryReserved
    Orders->>Shipping: RequestShipment
    Shipping->>Carrier: Submit stable reference
    alt Dispatch confirmed
        Shipping-->>Orders: ShipmentDispatched
        Orders->>Inventory: ConsumeReservation
    else Definitive refusal
        Shipping-->>Orders: ShipmentRejected
        Orders->>Inventory: ReleaseInventory
        Inventory-->>Orders: InventoryReleased
    else No response
        Shipping->>Carrier: Look up reference
    end
```

Orders starts PENDING. Insufficient stock ends in REJECTED. Success records INVENTORY_RESERVED and advances to SHIPMENT_PENDING when scheduling shipment. A refusal enters COMPENSATING until release confirms CANCELLED. Dispatch evidence marks DISPATCHED. Consuming a hold never decrements availability again.

An unresolved lookup moves the order to MANUAL_REVIEW with the hold intact. Only confirmed dispatch or definitive refusal resumes the corresponding branch. See [recovery](../reliability/failure-recovery.md).
