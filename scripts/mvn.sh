#!/usr/bin/env sh
# Chạy Maven trong container (không cần JDK/Maven cục bộ). Dùng: scripts/mvn.sh test
# Cache thư viện nằm ở ~/.m2/docker-cache nên các lần sau nhanh hơn.
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IMAGE="${MAVEN_IMAGE:-maven:3-eclipse-temurin-21}"
CACHE="${MAVEN_CACHE_DIR:-$HOME/.m2/docker-cache}"
mkdir -p "$CACHE"

exec docker run --rm \
  --user "$(id -u):$(id -g)" \
  -e HOME=/tmp \
  -v "$ROOT":/workspace \
  -v "$CACHE":/m2 \
  -w /workspace \
  "$IMAGE" \
  mvn -Dmaven.repo.local=/m2 "$@"
