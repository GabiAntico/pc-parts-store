#!/usr/bin/env bash
# Puts the payment orchestrator's source at ORCHESTRATOR_REF (a release tag) in .orchestrator/, where
# compose.yaml builds it from (D-016). Run it before the first `docker compose up --build`, and again after
# changing ORCHESTRATOR_REF. The values come from the environment or from .env.
#
# Usage: scripts/fetch-orchestrator.sh
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

# A setting from the environment wins; otherwise .env's, otherwise the default.
setting() {
  local name=$1 default=$2 value="${!1:-}"
  if [[ -z "$value" && -f .env ]]; then
    value="$(sed -n "s/^$name=//p" .env | tail -n 1)"
  fi
  printf '%s' "${value:-$default}"
}

ref="$(setting ORCHESTRATOR_REF v1.3.0)"
url="$(setting ORCHESTRATOR_REPOSITORY https://github.com/GabiAntico/payment-orchestrator.git)"
target=.orchestrator

if [[ ! -d "$target/.git" ]]; then
  git -c advice.detachedHead=false clone --quiet --depth 1 --branch "$ref" "$url" "$target"
else
  git -C "$target" fetch --quiet --depth 1 origin "$ref"
  git -C "$target" -c advice.detachedHead=false checkout --quiet --force FETCH_HEAD
fi

echo "Payment orchestrator $ref in $target ($(git -C "$target" rev-parse --short HEAD))"
