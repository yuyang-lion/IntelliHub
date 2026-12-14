#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

BUILD_ONLY=0
if [ "${1:-}" = "--build-only" ]; then
  BUILD_ONLY=1
fi

# Resolve Java (prefer working system JAVA_HOME / PATH, fallback to local .tools/jdk17)
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] && "$JAVA_HOME/bin/java" -version >/dev/null 2>&1; then
  JAVA_BIN="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1 && java -version >/dev/null 2>&1; then
  JAVA_BIN="$(command -v java)"
elif [ -x "$ROOT_DIR/.tools/jdk17/Contents/Home/bin/java" ]; then
  export JAVA_HOME="$ROOT_DIR/.tools/jdk17/Contents/Home"
  JAVA_BIN="$JAVA_HOME/bin/java"
elif [ -x "$ROOT_DIR/.tools/jdk17/bin/java" ]; then
  export JAVA_HOME="$ROOT_DIR/.tools/jdk17"
  JAVA_BIN="$JAVA_HOME/bin/java"
else
  echo "Error: Java 17+ not found. Please install JDK 17+ or set JAVA_HOME." >&2
  exit 1
fi

# Resolve Maven (prefer system mvn, fallback to local .tools/maven)
if command -v mvn >/dev/null 2>&1; then
  MVN_BIN="$(command -v mvn)"
elif [ -x "$ROOT_DIR/.tools/maven/bin/mvn" ]; then
  MVN_BIN="$ROOT_DIR/.tools/maven/bin/mvn"
else
  echo "Error: Maven not found. Please install Maven 3.9+ and ensure 'mvn' is in PATH." >&2
  exit 1
fi

if ! command -v npm >/dev/null 2>&1; then
  echo "Error: npm not found. Please install Node.js 20+." >&2
  exit 1
fi

echo "[1/3] Building Vue 3 production bundle..."
if [ ! -d frontend-vue/node_modules ]; then
  npm --prefix frontend-vue ci
fi
npm --prefix frontend-vue run build

echo "[2/3] Embedding frontend-vue/dist into Spring Boot static/..."
rm -rf backend-java/src/main/resources/static
mkdir -p backend-java/src/main/resources/static
cp -R frontend-vue/dist/. backend-java/src/main/resources/static/

echo "[3/3] Packaging single-port Spring Boot JAR..."
MVN_ARGS=(-f backend-java/pom.xml package -DskipTests)
if [ "${MVN_OFFLINE:-0}" = "1" ]; then
  MVN_ARGS=(-o "${MVN_ARGS[@]}")
fi
"$MVN_BIN" "${MVN_ARGS[@]}"

JAR_FILE="$(find backend-java/target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' | head -n 1)"
if [ -z "$JAR_FILE" ]; then
  echo "Error: Packaged Spring Boot JAR not found in backend-java/target/." >&2
  exit 1
fi

if [ "$BUILD_ONLY" = "1" ]; then
  echo "Build complete: $JAR_FILE"
  exit 0
fi

echo "Starting single-port platform on http://127.0.0.1:8080 ..."
set -a && [ -f .env ] && source .env && set +a
exec "$JAVA_BIN" -jar "$JAR_FILE"
