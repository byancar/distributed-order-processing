# Development

Run from the repository root with Linux containers. GNU Make is optional. On Windows with Docker in Ubuntu, use the WSL shell.

## Gradle multi-project build

The Gradle Wrapper pins Gradle 8.14.8. Run Gradle on JDK 21 and configure a JDK 25 toolchain
for compilation, tests and Spring Boot applications. Spring Boot 3.5.8 supports the Gradle 8.x
plugin line. Docker provides both JDKs. For a direct local build, set `JAVA_HOME` to JDK 21 and
install JDK 25, setting `JDK25_HOME` to its installation if auto-detection does not find it.

```sh
./gradlew build
./gradlew test
./gradlew :orders:bootJar
```

Use `gradlew.bat` on Windows. Gradle produces executable application JARs in
`orders/build/libs/`, `inventory/build/libs/`, `shipping/build/libs/` and `carrier/build/libs/`.
The `messaging` and `security` modules are shared Java libraries. The application version
is centralized in `gradle.properties`. The `copyOtelAgent` task resolves the pinned OpenTelemetry
agent for the Docker runtime image.

## Docker Compose and Make

| Make | Docker Compose equivalent |
| --- | --- |
| up / full | docker compose up --build -d |
| down | docker compose down |
| infra | docker compose up -d --wait postgres kafka redis |
| app | docker compose up -d --build --wait orders inventory shipping carrier |
| token | docker compose run --rm -T token |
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

The `token` target prints a JWT for the current Compose project. Set `TOKEN_SUBJECT` and
`TOKEN_TTL_SECONDS` in the environment for a custom subject and lifetime.
The signing key is created in the `auth-key` volume. For a direct JVM run, set `JWT_SECRET_FILE`
to a key file outside the repository or supply `JWT_SECRET` containing at least 32 bytes.
The CLI can initialize an external key file with `python tools/token_cli.py init --key-file /path/to/key`
and issue a token using the same file and the `issue` action. Python tool filenames must be
distinct from standard-library module names because the tools directory is first on `sys.path`.

Preview at http://localhost:8000. Static output is site/generated.

The [public documentation](https://byancar.github.io/distributed-order-processing/) is built from the same MkDocs configuration and deployed automatically by GitHub Actions when documentation changes reach `main`.

AGENTS.md guides both agents. Login once using the selected provider. Separate named volumes persist credentials. Agents edit Markdown and MkDocs navigation while the rest of the checkout is read-only. Review permissions and diffs.

For optional API billing, supply OPENAI_API_KEY or ANTHROPIC_API_KEY through a runtime secret.

```sh
docker compose -f compose.yaml -f compose.api.yaml run --rm --build codex update
docker compose -f compose.yaml -f compose.api.yaml run --rm --build claude update
```

Keep keys outside the checkout. Run docs-check after updates. Agents require no Docker socket. Testcontainers uses the local socket from the tests container.

## Releases

Releases follow semantic versioning. A tag such as v0.2.0 must match the version in `gradle.properties` and an entry in CHANGELOG.md.

Check the version locally using `make release-check TAG=v0.2.0` or the equivalent Docker command. Push an annotated tag after reviewing and committing the version changes.

```sh
docker compose run --rm --build --entrypoint python docs-check tools/release.py v0.2.0
git tag -a v0.2.0 -m "Release v0.2.0"
git push origin v0.2.0
```

The Release workflow validates the version and runs the CI verification job, including integration tests, smoke tests and the database audit. It packages the verified container image, attempts publication to GHCR and creates a GitHub Release with four executable JARs, a Linux amd64 Docker image archive and SHA256SUMS. The archived image remains available if the registry upload fails.

To run an available release image, check out the corresponding tag and use its image with Compose.

```sh
git checkout v0.2.0
export APP_IMAGE=ghcr.io/byancar/distributed-order-processing:v0.2.0
docker compose pull orders inventory shipping carrier
docker compose up --no-build -d --wait orders inventory shipping carrier prometheus
```

New GHCR packages initially have private visibility. The package owner can enable public downloads in the package settings. Alternatively, sign in to GHCR with an account and token authorized to read the package. The tagged source remains buildable with the usual Compose command.

The attached image archive also supports running a release without registry access. Download it and SHA256SUMS from the release page.

```sh
docker load --input distributed-order-processing-v0.2.0-linux-amd64.tar.gz
export APP_IMAGE=distributed-order-processing:v0.2.0
docker compose up --no-build -d --wait orders inventory shipping carrier prometheus
```

Verify downloaded assets using `sha256sum -c SHA256SUMS` in the download directory. Keep the Docker image tied to its release tag and digest. Update the changelog and the version in `gradle.properties` before the next release.
