# Contracts

## HTTP authentication

Business routes require a signed HS256 JWT in the `Authorization: Bearer <token>` header.
Missing, invalid, expired or wrong-audience tokens receive HTTP 401. The demo authenticates
the token subject and grants authenticated subjects access to the business routes.

Generate a local token using `make token` or `docker compose run --rm -T token` (default lifetime
3,600 seconds). Shipping obtains a short-lived service token for each Carrier HTTP call.
Swagger UI is available at `/swagger-ui.html` on ports 8080, 8081, 8082 and 8083, with JSON
at `/v3/api-docs`. Use **Authorize** with the generated token.
Swagger UI, OpenAPI, Actuator health, info and Prometheus endpoints are accessible for local operations.

## Business endpoints

| Endpoint | Behavior |
| --- | --- |
| POST /orders | 202 with orderId, PENDING and Location |
| GET /orders/{orderId} | 200 with status, version, updatedAt, carrierReference and reason |
| GET /inventory | Available stock |
| GET /inventory/reservations/{orderId} | Reservation status and items |
| GET /shipments/{reference} (carrier) | Persisted shipment outcome or 404 |
| PUT /shipments/{reference} (carrier) | Idempotent submission or 409 for a conflicting destination |

POST requires Idempotency-Key (1–200 characters). Equivalent requests return the original response. Changed requests with the same key return 409. Invalid input returns 400. Unknown IDs return 404. The demo uses a global key namespace.

```json
{"items":[{"sku":"BOX","quantity":1}],"destination":"DEPOT-4"}
```

Use 1–100 lines, positive quantities up to 1,000,000 units per SKU, uppercase SKU letters, digits, underscores or hyphens (max 64), and a destination (max 200). Duplicate lines are combined and sorted.

## Kafka

Envelopes contain messageId, type, schemaVersion (1), aggregateVersion, orderId, correlationId, causationId, occurredAt and payload. Kafka key is orderId. Preserve messageId during redelivery. Trace context travels in headers.

| Topic | Commands or events |
| --- | --- |
| inventory.commands | ReserveInventory (items), ReleaseInventory and ConsumeReservation (reservationId) |
| inventory.events | InventoryReserved, InventoryRejected, InventoryReleased, ReservationConsumed |
| shipping.commands | RequestShipment (destination, reservationId) |
| shipping.events | ShipmentDispatched, ShipmentRejected, ShipmentUncertain |

Inventory replies provide the reservation ID and optional reason. Shipping replies provide the carrier reference and optional reason. Each topic has three partitions and a matching .DLQ topic. Aggregate versions are local to the producer. Orders validates lifecycle transitions.
