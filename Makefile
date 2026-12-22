AGENT ?= codex
ifeq ($(filter codex claude,$(AGENT)),)
$(error Choose codex or claude)
endif
.PHONY: help up down build logs ps docs docs-build docs-check docs-update codex-login claude-login infra app test test-integration test-smoke test-load test-stress audit observability full release-check token
help:
	@echo "up down build logs ps | docs (preview) docs-build (compile) docs-check (validate)"
	@echo "codex-login claude-login docs-update AGENT=codex or claude"
	@echo "infra app test test-integration test-smoke test-load test-stress audit observability full"
	@echo "token (JWT bearer token, TOKEN_SUBJECT=developer TOKEN_TTL_SECONDS=3600)"
	@echo "release-check TAG=v0.2.0"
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
token:
	@docker compose run --rm -T token
infra:
	docker compose up -d --wait postgres kafka redis
app:
	docker compose up -d --build --wait orders inventory shipping carrier
test test-integration:
	docker compose run --rm --build tests
test-smoke:
	docker compose run --rm --build smoke
test-load:
	docker compose run --rm load --summary-export=/results/summary.json
test-stress:
	docker compose run --rm -e PROFILE=stress load --summary-export=/results/stress.json
audit:
	docker compose exec -T postgres sh /reconcile.sh
observability:
	docker compose up -d jaeger otel-collector prometheus
full: up
release-check:
	docker compose run --rm --build --entrypoint python docs-check tools/release.py $(TAG)
