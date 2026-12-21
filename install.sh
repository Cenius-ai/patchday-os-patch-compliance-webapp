#!/usr/bin/env bash

# Re-exec under bash when invoked with a POSIX sh (dash) so pipefail and arrays work.
if [ -z "${BASH_VERSION:-}" ]; then
    exec bash "$0" "$@"
fi
# Patchday install: build the runnable jar and prepare the workspace.
# Installs nothing system-wide — it uses only the Gradle wrapper and the JDK already present.
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ] && [ -f .env.example ]; then
    cp .env.example .env
    echo "Created .env from .env.example (all values are optional dev defaults)."
fi

mkdir -p data

if ! command -v java >/dev/null 2>&1; then
    echo "ERROR: java is not on PATH. Install JDK 21 first (see INSTALL.md)." >&2
    exit 1
fi

echo "Building the Patchday jar from the vendored dependency tree (no network access)…"
if [ -x ./gradlew ]; then
    sh ./gradlew --no-daemon -q build -x test
else
    gradle --no-daemon -q build -x test
fi

JAR=$(ls -S build/libs/*-all.jar 2>/dev/null | head -n 1 || true)
if [ -z "${JAR:-}" ]; then
    echo "ERROR: the build did not produce a runnable jar in build/libs." >&2
    exit 1
fi

echo "Install complete."
echo "  jar:   $JAR"
echo "  data:  ./data/patchday.mv.db (created and seeded on first start)"
echo "  next:  sh start.sh"
