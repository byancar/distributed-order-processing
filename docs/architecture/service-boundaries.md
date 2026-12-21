# Service boundaries

| Owner | Durable facts | Invariant |
| --- | --- | --- |
| Orders | Client key, order, Saga step, version | One order per client key |
| Inventory | Available quantities and reservations | No negative availability |
| Shipping | Carrier reference and dispatch evidence | One shipment per order |

Orders coordinates through [messages](../contracts/messaging.md). Only Inventory can release a hold. Only Shipping can interpret a carrier response. A cache miss never authorizes a transition.
