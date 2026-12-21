# Documentation maintenance

Review the current diff before starting an [agent](ai-agents.md). Run one interactive update at a time. Agents can edit the Markdown tree and README. The repository and Git metadata otherwise mount read-only. The Docker socket is never required by the agent.

Inspect the diff and new files. Verify each transition against the contracts, check Mermaid in the preview and run `docker compose run --rm --build docs-check check`. Commit reviewed edits manually.
