#!/usr/bin/env bash
# The end-to-end tests (D-026): the store and the payment orchestrator in Docker Compose, and Playwright buying,
# shipping, cancelling and refunding in a browser. CI runs this same script.
#
# Everything is its own: a Compose project, ports, a database and passwords made for the run. The local
# environment and its .env are not touched, and everything is deleted at the end.
#
# Usage: scripts/e2e.sh [arguments for playwright test]
#   KEEP=1 leaves the environment running, to look at it: http://localhost:18070
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

export COMPOSE_PROJECT_NAME=pc-parts-store-e2e
export ENV_FILE=.env.e2e
compose() {
  docker compose --env-file "$ENV_FILE" "$@"
}

random() {
  head -c 32 /dev/urandom | base64 | LC_ALL=C tr -dc 'A-Za-z0-9'
}

setting() {
  sed -n "s/^$1=//p" "$ENV_FILE" | tail -n 1
}

# Waits for an address to answer 2xx: containers answer a few seconds after they start.
wait_for() {
  local tries=60
  until curl -fsS -o /dev/null "$1" 2>/dev/null; do
    tries=$((tries - 1))
    if [[ "$tries" == 0 ]]; then
      echo "$1 did not answer." >&2
      return 1
    fi
    sleep 2
  done
}

finish() {
  local result=$?
  if [[ "$result" != 0 ]]; then
    echo "== Failed: the last lines of the applications" >&2
    compose logs --no-color --tail 60 backend orchestrator-api >&2 || true
  fi
  if [[ -n "${KEEP:-}" ]]; then
    echo "Left running. To delete it: docker compose -p $COMPOSE_PROJECT_NAME --env-file $ENV_FILE down --volumes"
  else
    compose down --volumes --remove-orphans > /dev/null 2>&1 || true
    rm -f "${ENV_FILE:?}"
  fi
  exit "$result"
}

cat > "$ENV_FILE" <<SETTINGS
# Written by scripts/e2e.sh for one run.
POSTGRES_PASSWORD=$(random)
ADMIN_PASSWORD=$(random)
FRONTEND_PORT=18070
BACKEND_PORT=18090
ORCHESTRATOR_API_PORT=18080
ORCHESTRATOR_PANEL_PORT=18081
SETTINGS
trap finish EXIT

echo "== Starting the store and the orchestrator"
scripts/fetch-orchestrator.sh
# What a run that was cut off left behind has other passwords.
compose down --volumes --remove-orphans > /dev/null 2>&1
compose up --build --detach --quiet-pull
wait_for http://127.0.0.1:18080/health/ready
scripts/setup-local-payments.sh
wait_for http://127.0.0.1:18070/api/v1/test-cards

# In Playwright's image, which has the browsers of its version. It shares the frontend's network, so the store is
# at localhost, as in a deployment with HTTPS: browsers give crypto.randomUUID (D-019) only to those.
version="$(sed -n 's/.*"@playwright\/test": "\([0-9.]*\)".*/\1/p' e2e/package.json)"
echo "== End-to-end tests (Playwright $version)"
mkdir -p e2e/test-results
ADMIN_PASSWORD="$(setting ADMIN_PASSWORD)"
ORCHESTRATOR_API_KEY="$(setting ORCHESTRATOR_API_KEY)"
export ADMIN_PASSWORD ORCHESTRATOR_API_KEY
MSYS_NO_PATHCONV=1 docker run --rm --init --ipc=host \
  --network "container:$(compose ps --quiet frontend)" \
  -v "$repo_root/e2e:/repo:ro" \
  -v "$repo_root/e2e/test-results:/results" \
  -v pc-parts-store-npm:/root/.npm \
  -e CI=true \
  -e BASE_URL=http://localhost:8080 \
  -e ORCHESTRATOR_URL=http://orchestrator-api:8080 \
  -e RESULTS_DIR=/results/last \
  -e ADMIN_PASSWORD -e ORCHESTRATOR_API_KEY \
  "mcr.microsoft.com/playwright:v$version-noble" \
  bash -c '
    set -euo pipefail
    mkdir /work
    tar -C /repo --exclude=./node_modules --exclude=./test-results -cf - . | tar -C /work -xf -
    cd /work
    npm ci --no-audit --no-fund
    npm run check
    npx playwright test "$@"
  ' bash "$@"

echo "== End-to-end tests passed"
