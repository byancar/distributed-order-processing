#!/bin/sh
set -eu
agent=$1
action=${2:-update}
if [ "${API_MODE:-0}" = 1 ]; then
    HOME=$(mktemp -d)
    export HOME
    if [ "$agent" = codex ]; then
        codex login --with-api-key < /run/secrets/openai
    else
        ANTHROPIC_API_KEY=$(cat /run/secrets/anthropic)
        export ANTHROPIC_API_KEY
    fi
fi
case "$action" in
    login)
        if [ "$agent" = codex ]; then exec codex login --device-auth; fi
        exec claude auth login ;;
    update)
        exec "$agent" "$(cat tools/update-docs.md)" ;;
    *) echo "Expected login or update" >&2; exit 2 ;;
esac
