#!/usr/bin/env bash
# Signs the store up as a merchant of the local orchestrator, and sends the orchestrator's webhooks to the store's
# backend (D-016, D-019). Run it once, with `docker compose up` running. It writes the store's API key, the
# webhook secret and a panel password into .env (which Git ignores), restarts the backend to read them, and
# prints no secret.
#
# Usage: scripts/setup-local-payments.sh
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

if [[ ! -f .env ]]; then
  echo "Create .env first: cp .env.example .env" >&2
  exit 1
fi
if grep -q '^ORCHESTRATOR_API_KEY=.' .env; then
  echo "The store already has an API key in .env: nothing to do."
  echo "To start over, remove the ORCHESTRATOR_ lines it wrote and run: docker compose down --volumes"
  exit 0
fi

port="$(sed -n 's/^ORCHESTRATOR_API_PORT=//p' .env | tail -n 1)"
api="http://127.0.0.1:${port:-8080}"
email="store@pcparts.example"
# About 40 random letters and digits: the panel's sign-in, kept only in .env. (head reads a fixed amount, so no
# command in the pipe is cut off early, which pipefail would turn into a silent exit.)
password="$(head -c 32 /dev/urandom | base64 | LC_ALL=C tr -dc 'A-Za-z0-9')"

# Prints the response body, or stops with the status the orchestrator answered. The first argument names the
# step; the request itself is never printed, since it carries the password or the API key.
call() {
  local step=$1 response status
  shift
  response="$(curl -sS -w '\n%{http_code}' "$@")"
  status="${response##*$'\n'}"
  if [[ "$status" != 2* ]]; then
    echo "The orchestrator answered $status to the $step." >&2
    echo "Is it running (docker compose up), and is this its first sign-up of $email?" >&2
    exit 1
  fi
  printf '%s' "${response%$'\n'*}"
}

# The JSON value of a string field, without jq.
field() {
  sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"
}

signed_up="$(call "sign-up" -X POST "$api/api/v1/auth/sign-up" -H 'Content-Type: application/json' \
  -d "{\"merchantName\": \"PC Parts Store\", \"email\": \"$email\", \"password\": \"$password\"}")"
api_key="$(printf '%s' "$signed_up" | field apiKey)"

# The backend's address inside the Compose network: allowed because the orchestrator runs as Development there.
endpoint="$(call "webhook endpoint" -X PUT "$api/api/v1/webhook-endpoint" -H "X-Api-Key: $api_key" -H 'Content-Type: application/json' \
  -d '{"url": "http://backend:8080/api/v1/webhooks/payments"}')"
secret="$(printf '%s' "$endpoint" | field secret)"

if [[ -z "$api_key" || -z "$secret" ]]; then
  echo "The orchestrator's answers had no API key or webhook secret." >&2
  exit 1
fi

{
  echo
  echo "# Written by scripts/setup-local-payments.sh: the store's merchant in the local orchestrator."
  echo "ORCHESTRATOR_API_KEY=$api_key"
  echo "ORCHESTRATOR_WEBHOOK_SECRET=$secret"
  echo "ORCHESTRATOR_PANEL_EMAIL=$email"
  echo "ORCHESTRATOR_PANEL_PASSWORD=$password"
} >> .env

docker compose up -d backend
echo "Done. The store pays through the local orchestrator."
echo "Its panel: http://localhost:8081, signed in with ORCHESTRATOR_PANEL_EMAIL and ORCHESTRATOR_PANEL_PASSWORD from .env."
