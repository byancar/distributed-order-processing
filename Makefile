AGENT ?= codex
ifeq ($(filter codex claude,$(AGENT)),)
$(error Choose codex or claude)
endif
.PHONY: help up down build logs ps docs docs-build docs-check docs-update codex-login claude-login
help:
	@echo "up down build logs ps | docs (preview) docs-build (compile) docs-check (validate)"
	@echo "codex-login claude-login docs-update AGENT=codex or claude"
up:
	docker compose up --build -d
down logs ps:
	docker compose $@ $(if $(filter logs,$@),-f)
build:
	docker compose --profile tools build
docs:
	docker compose up --build docs
docs-build docs-check:
	docker compose run --rm --build docs-check $(patsubst docs-%,%,$@)
docs-update:
	docker compose run --rm --build $(AGENT) update
codex-login claude-login:
	docker compose run --rm --build $(subst -login,,$@) login
