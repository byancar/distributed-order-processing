# ADR 008 — Order status cache

**Accepted**

## Context and decision

Repeated polling can saturate the primary. Use Redis cache-aside for status reads with short expiry.

## Consequences

Expect stale views and size database fallback for outages.
