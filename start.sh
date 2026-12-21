#!/usr/bin/env bash

# Re-exec under bash when invoked with a POSIX sh (dash) so pipefail and arrays work.
if [ -z "${BASH_VERSION:-}" ]; then
    exec bash "$0" "$@"
fi
# Patchday launcher: serves the API and the console on 0.0.0.0:$PORT (default 8080).
# Foreground process — this is the server. Stop it with Ctrl-C.
set -euo pipefail
cd "$(dirname "$0")"

EXTERNAL_PORT="${PORT:-}"
if [ -f .env ]; then
    set -a
    # shellcheck disable=SC1091
    . ./.env
    set +a
fi
if [ -n "${EXTERNAL_PORT}" ]; then
    PORT="${EXTERNAL_PORT}"
fi

mkdir -p data

JAR=$(ls -S build/libs/*-all.jar 2>/dev/null | head -n 1 || true)
if [ -z "${JAR:-}" ]; then
    echo "No jar found — building first (run 'sh install.sh' to do this ahead of time)."
    if [ -x ./gradlew ]; then
        sh ./gradlew --no-daemon -q build -x test
    else
        gradle --no-daemon -q build -x test
    fi
    JAR=$(ls -S build/libs/*-all.jar | head -n 1)
fi

PORT="${PORT:-8080}"
echo "Starting Patchday on 0.0.0.0:${PORT} (jar: ${JAR})"
exec java -jar "$JAR"
