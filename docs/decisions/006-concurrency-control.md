# ADR 006 — Inventory contention

**Proposed**

## Context and decision

Read then write races on the last unit. Use conditional stock updates and ordered locks instead of a distributed mutex.

## Consequences

Hot SKUs serialize. Measure lock waits and transaction retries.
