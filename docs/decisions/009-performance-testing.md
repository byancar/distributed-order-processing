# ADR 009 — Performance testing

**Accepted**

## Context and decision

Unit timings omit queue delays. Use k6 for smoke and load, then reconcile durable outcomes.

## Consequences

Benchmarks require repeatable fixtures and controlled carrier latency.
