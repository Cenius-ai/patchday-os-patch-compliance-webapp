#!/bin/sh
#
# Patchday builds with zero outbound network access: every dependency is vendored under libs/,
# so there is no wrapper download and no repository lookup. This launcher simply forwards to the
# Gradle installed on this machine (see INSTALL.md for the supported version).
#
#   sh gradlew build -x test
#   sh gradlew test
#   ./gradlew run
#
set -e
cd "$(dirname "$0")"

if command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
fi

echo "gradle was not found on PATH." >&2
echo "Patchday needs Gradle 8.x installed (it does not download one); see INSTALL.md." >&2
exit 127
