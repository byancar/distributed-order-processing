# Load profiles

| Profile | Virtual users | Minutes |
| --- | --- | --- |
| Smoke | 1 | 1 |
| Baseline | 10 | 5 |
| Normal | 50 | 10 |
| High | 100 | 10 |
| Stress | 200–500 | 15 |
| Spike | 10 → 500 → 10 | 5 |
| Soak | 50 | 60 |

Seed sufficient stock for the normal workload. Submit unique orders and poll status, then repeat with a hot SKU to expose contention. Record hardware, dataset, carrier latency and revision. Drain queues before checking conservation and [targets](../operations/performance-metrics.md).
