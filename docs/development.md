# Development

Run from the repository root with Linux containers. GNU Make is optional. On Windows with Docker in Ubuntu, use the WSL shell.

| Make | Docker Compose equivalent |
| --- | --- |
| up / full | docker compose up --build -d |
| down | docker compose down |
| infra | docker compose up -d --wait postgres kafka redis |
| app | docker compose up -d --build --wait orders inventory shipping carrier |
| test / test-integration | docker compose run --rm --build tests |
| test-smoke | docker compose run --rm --build smoke |
| test-load | docker compose run --rm load --summary-export=/results/summary.json |
| test-stress | docker compose run --rm -e PROFILE=stress load --summary-export=/results/stress.json |
| audit | docker compose exec -T postgres sh /reconcile.sh |
| observability | docker compose up -d jaeger otel-collector prometheus |
| docs | docker compose up --build docs |
| docs-build | docker compose run --rm --build docs-check build |
| docs-check | docker compose run --rm --build docs-check check |
| codex-login | docker compose run --rm --build codex login |
| claude-login | docker compose run --rm --build claude login |
| docs-update | docker compose run --rm --build codex update |
| docs-update AGENT=claude | docker compose run --rm --build claude update |

Preview at http://localhost:8000. Static output is site/generated.

AGENTS.md guides both agents. Login once using the selected provider. Separate named volumes persist credentials. Agents edit Markdown and MkDocs navigation while the rest of the checkout is read-only. Review permissions and diffs.

For optional API billing, supply OPENAI_API_KEY or ANTHROPIC_API_KEY through a runtime secret.

```sh
docker compose -f compose.yaml -f compose.api.yaml run --rm --build codex update
docker compose -f compose.yaml -f compose.api.yaml run --rm --build claude update
```

Keep keys outside the checkout. Run docs-check after updates. Agents require no Docker socket. Testcontainers uses the local socket from the tests container.
