#!/usr/bin/env bash
# Connects the store to the local orchestrator (D-016, D-019, D-021): signs the store up as a merchant, and sends
# the orchestrator's webhooks to the store's backend. Run it once, with `docker compose up` running; each step is
# skipped when .env already has what it writes. It writes the store's API key, the webhook secret and a panel
# password into .env (which Git ignores), restarts the backend to read them, and prints no secret.
#
# Usage: scripts/setup-local-payments.sh
#   ENV_FILE=<file> uses another settings file than .env, as scripts/e2e.sh does.
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

env_file="${ENV_FILE:-.env}"
if [[ ! -f "$env_file" ]]; then
  echo "Create $env_file first: cp .env.example $env_file" >&2
  exit 1
fi

port="$(sed -n 's/^ORCHESTRATOR_API_PORT=//p' "$env_file" | tail -n 1)"
api="http://127.0.0.1:${port:-8080}"
# Another email signs up another merchant, as when trying the script again without deleting the data.
email="${SETUP_EMAIL:-store@pcparts.example}"
start_over="To start over, remove the ORCHESTRATOR_ lines this script wrote and run: docker compose down --volumes"

# Prints the response body and its status on the last line, or stops when the orchestrator does not answer 2xx.
# The first argument names the step; the request itself is never printed, since it carries the password or the
# API key.
call() {
  local step=$1 response status
  shift
  response="$(curl -sS -w '\n%{http_code}' "$@")"
  status="${response##*$'\n'}"
  if [[ "$status" != 2* ]]; then
    echo "The orchestrator answered $status to the $step." >&2
    echo "Is it running (docker compose up)? $start_over" >&2
    exit 1
  fi
  printf '%s' "$response"
}

# The JSON value of a string field, without jq.
field() {
  sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"
}

# The value of a setting in the settings file.
setting() {
  sed -n "s/^$1=//p" "$env_file" | tail -n 1
}

changed=false

api_key="$(setting ORCHESTRATOR_API_KEY)"
if [[ -z "$api_key" ]]; then
  # About 40 random letters and digits: the panel's sign-in, kept only in .env. (head reads a fixed amount, so no
  # command in the pipe is cut off early, which pipefail would turn into a silent exit.)
  password="$(head -c 32 /dev/urandom | base64 | LC_ALL=C tr -dc 'A-Za-z0-9')"
  signed_up="$(call "sign-up" -X POST "$api/api/v1/auth/sign-up" -H 'Content-Type: application/json' \
    -d "{\"merchantName\": \"PC Parts Store\", \"email\": \"$email\", \"password\": \"$password\"}")"
  api_key="$(printf '%s' "${signed_up%$'\n'*}" | field apiKey)"
  if [[ -z "$api_key" ]]; then
    echo "The orchestrator's answer had no API key." >&2
    exit 1
  fi
  {
    echo
    echo "# Written by scripts/setup-local-payments.sh: the store's merchant in the local orchestrator."
    echo "ORCHESTRATOR_API_KEY=$api_key"
    echo "ORCHESTRATOR_PANEL_EMAIL=$email"
    echo "ORCHESTRATOR_PANEL_PASSWORD=$password"
  } >> "$env_file"
  echo "Signed the store up in the orchestrator."
  changed=true
fi

if [[ -z "$(setting ORCHESTRATOR_WEBHOOK_SECRET)" ]]; then
  # The backend's address inside the Compose network: allowed because the orchestrator runs as Development there.
  endpoint="$(call "webhook endpoint" -X PUT "$api/api/v1/webhook-endpoint" -H "X-Api-Key: $api_key" \
    -H 'Content-Type: application/json' -d '{"url": "http://backend:8080/api/v1/webhooks/payments"}')"
  # The secret comes only in the 201 that creates the endpoint; a 200 means one existed already.
  if [[ "${endpoint##*$'\n'}" != 201 ]]; then
    echo "The store already had a webhook endpoint, whose secret is not in .env and cannot be shown again." >&2
    echo "$start_over" >&2
    exit 1
  fi
  secret="$(printf '%s' "${endpoint%$'\n'*}" | field secret)"
  if [[ -z "$secret" ]]; then
    echo "The orchestrator's answer had no webhook secret." >&2
    exit 1
  fi
  echo "ORCHESTRATOR_WEBHOOK_SECRET=$secret" >> "$env_file"
  echo "Sent the orchestrator's webhooks to the store."
  changed=true
fi

if [[ "$changed" == false ]]; then
  echo "The store is already connected to the orchestrator: nothing to do."
  echo "$start_over"
  exit 0
fi

docker compose --env-file "$env_file" up -d backend
echo "Done. The store pays through the local orchestrator and hears from it."
echo "Its panel: http://localhost:8081, signed in with ORCHESTRATOR_PANEL_EMAIL and ORCHESTRATOR_PANEL_PASSWORD from .env."
