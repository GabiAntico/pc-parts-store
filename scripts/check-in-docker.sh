#!/usr/bin/env bash
# Runs the same checks as CI inside containers, on a copy of the working tree (D-012). Useful when the
# host cannot run them (for example, Windows with Smart App Control enforced) or to reproduce CI exactly.
#
# The backend's integration tests start PostgreSQL with Testcontainers, so the container gets the host's
# Docker socket and reaches the containers it starts through the host.
#
# The frontend runs in the official Node image, with the npm cache kept in a volume.
#
# Usage: scripts/check-in-docker.sh
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
java_version="$(tr -d '[:space:]' < "$repo_root/backend/.java-version")"

# MSYS_NO_PATHCONV stops Git Bash on Windows from rewriting the container paths. The Maven repository is
# kept in a volume between runs.
echo "== Backend: format, build and test (Java $java_version)"
MSYS_NO_PATHCONV=1 docker run --rm \
  -v "$repo_root/backend:/repo:ro" \
  -v pc-parts-store-m2:/root/.m2 \
  -v /var/run/docker.sock:/var/run/docker.sock \
  --add-host=host.docker.internal:host-gateway \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  "eclipse-temurin:$java_version-jdk" \
  bash -c '
    set -euo pipefail
    mkdir /work
    tar -C /repo --exclude=./target -cf - . | tar -C /work -xf -
    cd /work
    chmod +x mvnw
    ./mvnw --batch-mode --no-transfer-progress spotless:check verify
  '

node_version="$(tr -d '[:space:]' < "$repo_root/frontend/.nvmrc")"

# node_modules is installed inside the container, on its copy of the tree: never the host's.
echo "== Frontend: format, lint, test and build (Node $node_version)"
MSYS_NO_PATHCONV=1 docker run --rm \
  -v "$repo_root/frontend:/repo:ro" \
  -v pc-parts-store-npm:/root/.npm \
  -e CI=true \
  -e NG_CLI_ANALYTICS=false \
  "node:$node_version-alpine" \
  sh -c '
    set -eu
    mkdir /work
    tar -C /repo --exclude=./node_modules --exclude=./dist --exclude=./.angular -cf - . | tar -C /work -xf -
    cd /work
    npm ci --no-audit --no-fund
    npm run format:check
    npm run lint
    npm test
    npm run build
  '

echo "== All checks passed"
