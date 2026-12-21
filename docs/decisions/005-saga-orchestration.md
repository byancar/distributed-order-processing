# ADR 005 — Saga coordination

**Accepted**

## Context and decision

Choreography distributes recovery policy. Let Orders record each step and request compensation.

## Consequences

Orders must recover stalled workflows and handle late replies.
