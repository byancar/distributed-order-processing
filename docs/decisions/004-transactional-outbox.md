# ADR 004 — Transactional outbox

**Proposed**

## Context and decision

A crash can separate a commit from a direct send. Write a local outbox row with the change and poll it.

## Consequences

Allow duplicate sends and monitor relay age.
