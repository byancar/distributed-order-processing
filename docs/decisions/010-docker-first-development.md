# ADR 010 — Docker-first tooling

**Proposed**

## Context and decision

Host-specific runtimes drift. Distribute MkDocs and agents through Compose and keep Make optional.

## Consequences

First builds need network access and a Linux container runtime.
