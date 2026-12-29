#!/usr/bin/env sh
# Quét từng chỉ số (mono) với đội cân bằng để so sánh giá trị của 8 rating trong MatchEngine.
# Chạy trong container (không cần JDK cục bộ). Dùng:
#   scripts/stat-contribution.sh [games_per_pair] [baseline] [min] [max] [meta|ALL] [step]
# Mặc định: 4000 trận, baseline 50, quét 20..90, meta BALANCED, bước 5.  Ví dụ: scripts/stat-contribution.sh 4000 50 20 90 ALL
# Chỉ đọc: gọi MatchEngine.simulate, không ghi DB, không sửa engine.
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
IMAGE="${MAVEN_IMAGE:-maven:3-eclipse-temurin-21}"
CACHE="${MAVEN_CACHE_DIR:-$HOME/.m2/docker-cache}"
mkdir -p "$CACHE"

# Engine dùng Lombok nên phải biên dịch bằng Maven (ra target/classes như bản build thường), rồi chạy StatContribution.java với classpath đó.
exec docker run --rm \
  --user "$(id -u):$(id -g)" \
  -e HOME=/tmp \
  -v "$ROOT":/workspace \
  -v "$CACHE":/m2 \
  -w /workspace \
  "$IMAGE" \
  sh -c 'mvn -q -Dmaven.repo.local=/m2 -DskipTests compile && java -cp target/classes scripts/StatContribution.java "$@"' sh "$@"
