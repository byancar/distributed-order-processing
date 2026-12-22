# Testing

```sh
docker compose run --rm --build tests
docker compose run --rm smoke
docker compose run --rm -e PROFILE=normal load --summary-export=/results/summary.json
docker compose exec -T postgres sh /reconcile.sh
```

The tests container runs `./gradlew build` using the Java 25 toolchain. JUnit and Mockito exercise input rules, JWT validation and carrier reconciliation. Testcontainers exercise PostgreSQL, Kafka and Redis, concurrent keys, last-unit contention, multi-line rejection, duplicate delivery, DLQ and shipping retries. The tests container requires a Docker socket.

The k6 smoke suite checks JWT enforcement, Swagger availability, readiness, dispatch, duplicate submission, insufficient stock, compensation, lost carrier response and key conflicts. The local k6 containers issue and renew bearer tokens using the signing key volume. An externally supplied API_TOKEN can also be passed to k6. The smoke suite uses one workflow iteration with a three-minute deadline and waits up to 60 seconds for each order outcome to allow Kafka consumer groups to recover after restart.

| Profile | VUs | Duration |
| --- | ---: | --- |
| quick | 5 | 30s |
| baseline | 10 | 5m |
| normal | 50 | 10m |
| high | 100 | 10m |
| stress | 200–500 | 15m |
| spike | 10 → 500 → 10 | 5m |
| soak | 50 | 60m |

Normal-load goals are p95 submission <500 ms, lookup <200 ms, end-to-end <5 s and unexpected HTTP errors <1%. All profiles verify dispatch, reservation consumption and the carrier reference. Run audit after traffic stops. It waits for the system to settle, compares final order, reservation and shipment records, and checks conservation of seeded inventory.

Record hardware, revision, stock and carrier settings. Goals are provisional. GitHub Actions verifies code, docs and smoke tests on changes. Load runs on schedule or manual dispatch.

Initial local WSL2 run (2026-12-21, quick profile) processed 199 orders in 30 seconds with five VUs, zero HTTP failures and 776 ms end-to-end p95. The full normal-load benchmark remains to be measured.
