#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
if [ -f "$ROOT_DIR/.env" ]; then
  set -a
  source "$ROOT_DIR/.env"
  set +a
fi

MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
MYSQL_PORT="${MYSQL_PORT:-3306}"
MYSQL_USER="${MYSQL_USER:-root}"
MYSQL_PASSWORD="${MYSQL_PASSWORD:-}"
MYSQL_DATABASE="${MYSQL_DATABASE:-mcp_platform}"

echo "[reset-demo-db] Dropping and recreating database: ${MYSQL_DATABASE} on ${MYSQL_HOST}:${MYSQL_PORT}"

if command -v mysql >/dev/null 2>&1; then
  MYSQL_PWD="$MYSQL_PASSWORD" mysql -h "$MYSQL_HOST" -P "$MYSQL_PORT" -u "$MYSQL_USER" \
    -e "DROP DATABASE IF EXISTS \`${MYSQL_DATABASE}\`; CREATE DATABASE \`${MYSQL_DATABASE}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
else
  JAVA_BIN="$ROOT_DIR/.tools/jdk17/Contents/Home/bin/java"
  [ -x "$JAVA_BIN" ] || JAVA_BIN="java"
  JDBC_JAR="$(find "$HOME/.m2/repository/com/mysql/mysql-connector-j" -name "mysql-connector-j-*.jar" | head -n 1)"
  if [ -z "$JDBC_JAR" ]; then
    echo "[reset-demo-db] Error: neither mysql CLI nor mysql-connector-j jar found." >&2
    exit 1
  fi
  TMP_JAVA="$(mktemp /tmp/ResetMcpDbXXXXXX.java)"
  trap 'rm -f "$TMP_JAVA"' EXIT
  cat > "$TMP_JAVA" <<'EOF'
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class ResetMcpDb {
    public static void main(String[] args) throws Exception {
        String host = args[0], port = args[1], user = args[2], pwd = args[3], db = args[4];
        String url = "jdbc:mysql://" + host + ":" + port + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection conn = DriverManager.getConnection(url, user, pwd);
             Statement st = conn.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS `" + db + "`");
            st.execute("CREATE DATABASE `" + db + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
    }
}
EOF
  "$JAVA_BIN" -cp "$JDBC_JAR" "$TMP_JAVA" "$MYSQL_HOST" "$MYSQL_PORT" "$MYSQL_USER" "$MYSQL_PASSWORD" "$MYSQL_DATABASE"
fi

echo "[reset-demo-db] Done. Restart Spring Boot to auto-initialize schema.sql & DataSeeder."
