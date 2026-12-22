# ADR 012 — HTTP bearer authentication and OpenAPI

**Accepted**

## Context and decision

Apply authentication at each service's HTTP presentation boundary using Spring Security
resource servers with HS256 JWTs. A shared security library defines the issuer, audience,
signing and expiration rules. Tokens identify authenticated subjects in this single-warehouse
demo. Shipping signs a five-minute token for its Carrier HTTP calls.

Compose initializes a cryptographically random signing key in a persistent named volume,
with read-only mounts for application and token-generation containers. Provide a local
`make token` command and interactive Swagger UI with a JWT bearer security scheme.

Expose readiness, health, info, metrics and OpenAPI discovery endpoints for the local
development and monitoring workflow.

## Consequences

HTTP callers need a valid token. The local signing key persists across restarts and allows
any holder of it to issue tokens. Production deployments should use managed identity
and signing keys, HTTPS and appropriate authorization policies. Kafka and database access
remain governed by the service infrastructure.
