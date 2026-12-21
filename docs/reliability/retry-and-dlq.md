# Retry and dead letters

Retry transient failures with capped exponential backoff and jitter. After the retry budget, send the original envelope, source offset, attempt count and sanitized failure to a topic-specific DLQ. Route malformed payloads directly there. Acknowledge the source only after durable handoff.

Inspect the cause and current Saga step. Correct the consumer or data contract, then replay one compatible record with its original identity and partition key. Verify the receipt and business outcome before draining the remaining batch. Never blindly replay a carrier submission.
