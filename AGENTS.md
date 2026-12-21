# Working agreements

This repository implements a single-warehouse dispatch system. Read README.md and docs/architecture.md before editing. Write documentation in English.

- Prefer Docker Compose. Keep equivalent Make targets and direct commands in sync. Run `docker compose run --rm --build docs-check check` after edits. Report any checks you could not run.
- Preserve user edits. Review staged, unstaged and new files. Never commit or publish without authorization. Keep keys and session files outside the repository.
- Group Java 25 and Spring Boot code by service and business responsibility. Keep domain transitions separate from transport adapters. Orders orchestrates the Saga. Never access another service's tables or use distributed transactions.
- Protect stock with conditional writes. Persist outbox records and deduplication keys atomically with business effects. Treat Redis as disposable. Reconcile uncertain carrier outcomes before compensating.
- Cover rules with JUnit 5, integration boundaries with Testcontainers and traffic scenarios with k6. Test retries and concurrency. Distinguish measurements from targets.
- Review documentation impact for each behavior change. Update contracts, diagrams and recovery steps together. Record significant decisions in numbered ADRs. Supersede accepted decisions with new records.
