#!/usr/bin/env bash
# Una instancia PostgreSQL nueva por ejecución; nunca conecta con el servidor principal.
set -euo pipefail
cd "$(dirname "$0")/.."
PG_BIN="${PG_BIN:-$(pg_config --bindir)}"
for tool in initdb pg_ctl createdb; do
    test -x "$PG_BIN/$tool" || { echo "Falta $PG_BIN/$tool (instala PostgreSQL o define PG_BIN)" >&2; exit 1; }
done
TEST_CLUSTER=$(mktemp -d /tmp/parkingapp-test.XXXXXX)
cleanup() {
    "$PG_BIN/pg_ctl" -D "$TEST_CLUSTER/data" -m immediate -w stop >/dev/null 2>&1 || true
    rm -rf "$TEST_CLUSTER"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
export PARKINGAPP_TEST_PORT
PARKINGAPP_TEST_PORT=$(python3 - <<'PY'
import socket
with socket.socket() as sock:
    sock.bind(('127.0.0.1', 0))
    print(sock.getsockname()[1])
PY
)
"$PG_BIN/initdb" -D "$TEST_CLUSTER/data" -U parkingapp_test -A trust --no-locale -E UTF8 >"$TEST_CLUSTER/init.log"
"$PG_BIN/pg_ctl" -D "$TEST_CLUSTER/data" -l "$TEST_CLUSTER/server.log" \
    -o "-h 127.0.0.1 -p $PARKINGAPP_TEST_PORT -k $TEST_CLUSTER" -w start
"$PG_BIN/createdb" -h 127.0.0.1 -p "$PARKINGAPP_TEST_PORT" -U parkingapp_test parkingapp_test
export PARKINGAPP_JWT_SECRETO="${PARKINGAPP_JWT_SECRETO:-$(openssl rand -base64 32)}"
./mvnw test "$@"
