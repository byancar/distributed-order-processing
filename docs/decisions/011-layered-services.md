# ADR 011 — Layered service internals

**Accepted**

## Context and decision

Orders, Inventory, Shipping and Carrier previously colocated transport, business logic and data
access in the same package. Organize each service into presentation, application, domain and
infrastructure layers. Keep entry points thin, extract framework-independent business rules into
the domain, and centralize SQL in service-owned repositories.

Application services define transaction boundaries and coordinate repositories and the shared
messaging library. The package structure retains independent deployment and database ownership
from [ADR 001](001-microservices.md). Public HTTP and Kafka contracts and the database schema
remain compatible.

## Consequences

The same layer structure applies in every service. Domain decisions can be unit-tested without
external infrastructure. Integration tests still verify persistence, transaction atomicity,
message delivery and concurrency at the service boundary.
