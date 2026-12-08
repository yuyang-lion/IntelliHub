#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

echo "[1/3] Building Vue 3 production bundle..."
npm --prefix frontend-vue run build

echo "[2/3] Embedding frontend-vue/dist into Spring Boot static/..."
rm -rf backend-java/src/main/resources/static
mkdir -p backend-java/src/main/resources/static
cp -R frontend-vue/dist/. backend-java/src/main/resources/static/

echo "[3/3] Packaging single-port Spring Boot JAR..."
JAVA_HOME="$ROOT_DIR/.tools/jdk17/Contents/Home" \
  "$ROOT_DIR/.tools/maven/bin/mvn" -f backend-java/pom.xml -o package -DskipTests

echo "Starting single-port platform on http://127.0.0.1:8080 ..."
set -a && [ -f .env ] && source .env && set +a
exec "$ROOT_DIR/.tools/jdk17/Contents/Home/bin/java" -jar backend-java/target/mcp-platform-backend-2.2.0.jar
