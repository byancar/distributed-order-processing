# Documentation agents

Run only the provider you want. Keep credentials outside the checkout. The agent sees repository content and may send relevant text to its provider. Review permissions before approving actions.

| Make target | Direct equivalent |
| --- | --- |
| codex-login | docker compose run --rm --build codex login |
| claude-login | docker compose run --rm --build claude login |
| docs-update | docker compose run --rm --build codex update |
| docs-update AGENT=claude | docker compose run --rm --build claude update |

Complete the device login in your browser for Codex or follow the Claude login URL and paste the returned code if prompted. Separate named volumes preserve login across container recreation. Treat volumes as sensitive. Removing volumes deletes sessions.

## Optional API billing

Supply OPENAI_API_KEY or ANTHROPIC_API_KEY through your shell secret manager. Run the corresponding command below. Compose mounts the selected secret at runtime. The agent uses a temporary home for API mode. API usage may incur charges.

```sh
docker compose -f compose.yaml -f compose.api.yaml run --rm --build codex update
docker compose -f compose.yaml -f compose.api.yaml run --rm --build claude update
```

Use a trusted checkout with write access to docs and README.md for UID 1000 on native Linux. Avoid storing private files in this checkout.
