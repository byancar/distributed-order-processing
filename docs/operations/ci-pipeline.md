# Proposed GitHub Actions pipeline

Run strict documentation checks on pull requests without credentials. Once services exist, compile in containers, run unit and Testcontainers tests, start isolated Compose services, wait for readiness and gate merges on k6 smoke checks. Collect diagnostics on failure and always tear down disposable test resources.

Schedule load tests on isolated runners or start manually. Archive latency distributions, error counts, resource metrics and reconciliation reports with the revision. No CI workflow is active yet.
