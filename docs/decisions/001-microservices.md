# ADR 001 — Independent ownership

**Proposed**

## Context and decision

A modular monolith simplifies deployment. Separate Orders, Inventory and Shipping to isolate carrier failures and scale contention separately.

## Consequences

Operators must trace a request across processes.
