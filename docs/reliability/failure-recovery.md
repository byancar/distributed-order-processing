# Failure recovery

| Symptom | Evidence | Action |
| --- | --- | --- |
| Accepted order stuck | Old unpublished outbox row | Restore Kafka and drain backlog |
| Consumer restarted after commit | Duplicate receipt | Skip effects and acknowledge |
| Carrier timeout | Pending reference | Query by reference and retain stock |
| Confirmed refusal | Rejection event | Release hold and wait for acknowledgement |
| Duplicate release | Inactive reservation | Return prior outcome |
| Cache unavailable | Redis errors | Bypass cache |

If carrier evidence conflicts, suspend automatic actions. Record the operator, reference, evidence and decision before resuming the [Saga](../architecture/saga-orchestration.md).
