# ADR 002 — Kafka messaging

**Proposed**

## Context and decision

Synchronous calls couple availability. Use Kafka to buffer commands across outages.

## Consequences

Handle redelivery and monitor consumer lag.
