# ADR 007 — Durable deduplication

**Proposed**

## Context and decision

Cache eviction can erase a receipt. Enforce unique keys in PostgreSQL in the business transaction.

## Consequences

Plan retention around replay windows and preserve domain uniqueness.
