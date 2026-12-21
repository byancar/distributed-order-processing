# Docker tasks

GNU Make is optional. Use the commands directly on Windows, macOS or Linux.

| Make target | Direct equivalent |
| --- | --- |
| up | docker compose up --build -d |
| down | docker compose down |
| ps | docker compose ps |
| logs | docker compose logs -f |
| build | docker compose --profile tools build |
| docs | docker compose up --build docs |
| docs-build | docker compose run --rm --build docs-check build |
| docs-check | docker compose run --rm --build docs-check check |

Build exports to site/generated. Check uses temporary output. The default preview binds only to localhost. The tools profile contains optional validation and agent services.

Future profiles infra, app, observability, test and performance will separate brokers and stores, Java services and carrier simulator, telemetry, integration tests and k6. Planned targets include infra, app, test, test-integration, test-smoke, test-load, test-stress, observability and full. None run today.
