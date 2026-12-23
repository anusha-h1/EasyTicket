#!/bin/bash
set -euo pipefail
umask 077
# This container is a disposable showcase. No host database or volume is used.
work=$(mktemp -d)
secret() { od -An -N32 -tx1 /dev/urandom | tr -d ' \n'; }
export DB_USER=ticket DB_PASSWORD="$(secret)" JWT_SECRET="$(secret)"
export DB_HOST=127.0.0.1 DB_PORT=3306 DB_NAME=easyticket_db
export PORT="${PORT:-10000}" SPRING_PROFILES_ACTIVE=showcase
mysql_args=(--no-defaults --datadir="$work/data" --socket="$work/mysql.sock"
  --pid-file="$work/mysql.pid" --secure-file-priv=NULL --skip-log-bin
  --mysqlx=OFF --performance-schema=OFF --innodb-buffer-pool-size=32M
  --innodb-log-buffer-size=2M --innodb-redo-log-capacity=16M
  --key-buffer-size=1M --table-open-cache=100 --max-connections=10
  --temptable-max-ram=8M --skip-name-resolve --bind-address=127.0.0.1)
mysqld "${mysql_args[@]}" --initialize-insecure
cat > "$work/bootstrap.sql" <<SQL
ALTER USER 'root'@'localhost' IDENTIFIED BY '$(secret)' ACCOUNT LOCK;
CREATE DATABASE easyticket_db CHARACTER SET utf8mb4;
CREATE USER 'ticket'@'127.0.0.1' IDENTIFIED BY '$DB_PASSWORD';
GRANT SELECT,INSERT,UPDATE,DELETE,CREATE,REFERENCES,INDEX ON easyticket_db.* TO 'ticket'@'127.0.0.1';
SQL
mysqld "${mysql_args[@]}" --init-file="$work/bootstrap.sql" &
db=$!
stop() {
  if [[ -n "${app:-}" ]]; then kill "$app" 2>/dev/null || true; fi
  kill "$db" 2>/dev/null || true
  wait || true
}
trap stop EXIT
trap 'exit 0' TERM INT
for attempt in {1..90}; do
  kill -0 "$db"
  if MYSQL_PWD="$DB_PASSWORD" mysql --no-defaults -h127.0.0.1 -uticket easyticket_db -e 'SELECT 1' >/dev/null 2>&1; then
    break
  fi
  if [[ $attempt == 90 ]]; then echo 'Database readiness timed out' >&2; exit 1; fi
  sleep 1
done
: > "$work/bootstrap.sql"
java -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -Xms48m -Xmx176m -Xss512k \
  -XX:MaxDirectMemorySize=24m -XX:ReservedCodeCacheSize=48m \
  -Djava.awt.headless=true -jar /opt/easyticket.jar &
app=$!
wait -n "$app" "$db"
exit 1
