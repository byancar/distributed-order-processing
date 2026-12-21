FROM node:22-bookworm
RUN apt-get update && apt-get install -y --no-install-recommends python3 && rm -rf /var/lib/apt/lists/*
RUN npm install -g @openai/codex@0.114.0 @anthropic-ai/claude-code@2.1.80 && git config --system --add safe.directory /project
COPY entrypoint.sh /
ENV HOME=/home/node GIT_OPTIONAL_LOCKS=0 DISABLE_AUTOUPDATER=1
USER node
