# Proposed HTTP contract

POST /orders accepts an Idempotency-Key header and a JSON body such as `{"items":[{"sku":"BOX","quantity":1}],"destination":"DEPOT-4"}`. Require a destination, nonempty items and positive integer quantities. Invalid input returns 400.

Commit the client-scoped key, normalized payload fingerprint, order and reserve command together. Return 202 with orderId and Location. A matching retry returns the original response. Reusing a key with different input returns 409.

GET /orders/{orderId} returns 200 with orderId, status, version and updatedAt or 404 for an unknown ID. Acceptance does not guarantee stock. See [states](../architecture/saga-orchestration.md).
