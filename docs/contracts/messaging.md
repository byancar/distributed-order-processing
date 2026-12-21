# Proposed Kafka contracts

Key all records by orderId. Include messageId, type, schemaVersion, aggregateVersion, correlationId, causationId and occurredAt in UTC. Carry trace context in headers. Keep the same messageId on redelivery.

| Command | Payload beyond orderId | Outcome |
| --- | --- | --- |
| ReserveInventory | SKU quantities | InventoryReserved or InventoryRejected |
| RequestShipment | Destination and reservation ID | ShipmentDispatched, ShipmentRejected or ShipmentUncertain |
| ReleaseInventory | Reservation ID | InventoryReleased |
| ConsumeReservation | Reservation ID | ReservationConsumed |

Route commands to inventory.commands or shipping.commands. Publish replies to inventory.events or shipping.events with the reservation ID, carrier reference or rejection reason as applicable. ShipmentUncertain starts review. Compare versions within the producing aggregate only. Partition ordering does not extend across topics.
