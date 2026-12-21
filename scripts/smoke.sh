#!/usr/bin/env bash

# Re-exec under bash when invoked with a POSIX sh (dash) so pipefail and arrays work.
if [ -z "${BASH_VERSION:-}" ]; then
    exec bash "$0" "$@"
fi
# End-to-end smoke test against a running Patchday instance.
#
#   sh start.sh &            # in one terminal
#   bash scripts/smoke.sh    # in another
#
# Proves the whole point of the product: signing in, assigning an erratum to a host,
# marking it applied, and the owning host group's compliance percentage moving.
set -uo pipefail
cd "$(dirname "$0")/.."

BASE="${BASE_URL:-http://127.0.0.1:${PORT:-8080}}"
DEMO_EMAIL="${DEMO_EMAIL:-cenius@cenius.ai}"
DEMO_PASSWORD="${DEMO_PASSWORD:-cenius}"

JAR=$(mktemp)
BODY=$(mktemp)
trap 'rm -f "$JAR" "$BODY"' EXIT

fail() {
    echo "FAIL: $*" >&2
    exit 1
}

pass() {
    echo "ok   $*"
}

# Prints the numbers following every "key": occurrence, one per line.
numbers_for() {
    grep -o "\"$1\":[0-9][0-9]*" "$2" | cut -d: -f2
}

echo "Patchday smoke test against ${BASE}"

# 1. An unauthenticated client is refused, and the script carries on.
ANON_CODE=$(curl -s -o "$BODY" -w '%{http_code}' "${BASE}/api/hosts")
[ "$ANON_CODE" = "401" ] || fail "expected 401 from /api/hosts without a session, got ${ANON_CODE}"
pass "unauthenticated GET /api/hosts -> 401"

# 2. Sign in with the seeded demo account.
LOGIN_CODE=$(curl -s -c "$JAR" -o "$BODY" -w '%{http_code}' \
    -X POST "${BASE}/api/auth/login" \
    -H 'Content-Type: application/json' \
    -d "{\"email\":\"${DEMO_EMAIL}\",\"password\":\"${DEMO_PASSWORD}\"}")
[ "$LOGIN_CODE" = "200" ] || fail "sign-in failed (${LOGIN_CODE}): $(cat "$BODY")"
pass "signed in as ${DEMO_EMAIL}"

# 3. List hosts.
HOSTS_CODE=$(curl -s -b "$JAR" -o "$BODY" -w '%{http_code}' "${BASE}/api/hosts")
[ "$HOSTS_CODE" = "200" ] || fail "listing hosts failed (${HOSTS_CODE})"
HOST_COUNT=$(grep -o '"hostname"' "$BODY" | wc -l | tr -d ' ')
[ "$HOST_COUNT" -gt 0 ] || fail "no hosts returned by the API"
pass "GET /api/hosts -> ${HOST_COUNT} hosts"

# 4. Pick the least compliant host group and a host inside it.
curl -s -b "$JAR" -o "$BODY" "${BASE}/api/dashboard/summary" || fail "dashboard summary failed"
GROUP_ID=$(numbers_for groupId "$BODY" | head -n 1)
[ -n "${GROUP_ID:-}" ] || fail "could not read a host group from the dashboard summary"

curl -s -b "$JAR" -o "$BODY" "${BASE}/api/compliance/groups" || fail "compliance call failed"
PERCENT_BEFORE=$(paste -d: <(numbers_for groupId "$BODY") <(numbers_for compliancePercent "$BODY") \
    | awk -F: -v g="$GROUP_ID" '$1 == g { print $2 }')
[ -n "${PERCENT_BEFORE:-}" ] || fail "could not read compliance for group ${GROUP_ID}"
pass "host group ${GROUP_ID} starts at ${PERCENT_BEFORE}% compliance"

curl -s -b "$JAR" -o "$BODY" "${BASE}/api/hosts?groupId=${GROUP_ID}" || fail "host filter failed"
HOST_ID=$(numbers_for id "$BODY" | head -n 1)
[ -n "${HOST_ID:-}" ] || fail "no host found in group ${GROUP_ID}"

# 5. Assign the first erratum the host does not already carry.
curl -s -b "$JAR" -o "$BODY" "${BASE}/api/errata" || fail "errata call failed"
ASSIGNMENT_ID=""
for ERRATA_ID in $(numbers_for id "$BODY"); do
    CODE=$(curl -s -b "$JAR" -o "$BODY" -w '%{http_code}' \
        -X POST "${BASE}/api/hosts/${HOST_ID}/patches" \
        -H 'Content-Type: application/json' \
        -d "{\"errataId\":${ERRATA_ID}}")
    if [ "$CODE" = "201" ]; then
        ASSIGNMENT_ID=$(numbers_for id "$BODY" | head -n 1)
        pass "assigned erratum ${ERRATA_ID} to host ${HOST_ID} (assignment ${ASSIGNMENT_ID})"
        break
    fi
    [ "$CODE" = "409" ] || fail "unexpected ${CODE} while assigning erratum ${ERRATA_ID}"
done
[ -n "${ASSIGNMENT_ID:-}" ] || fail "every erratum is already assigned to host ${HOST_ID}"

# 6. Mark it applied.
APPLY_CODE=$(curl -s -b "$JAR" -o "$BODY" -w '%{http_code}' \
    -X PATCH "${BASE}/api/patch-assignments/${ASSIGNMENT_ID}" \
    -H 'Content-Type: application/json' \
    -d '{"status":"APPLIED"}')
[ "$APPLY_CODE" = "200" ] || fail "marking the patch applied failed (${APPLY_CODE}): $(cat "$BODY")"
grep -q '"status":"APPLIED"' "$BODY" || fail "the assignment did not report APPLIED"
pass "marked assignment ${ASSIGNMENT_ID} as APPLIED"

# 7. Compliance for the owning group must have moved.
curl -s -b "$JAR" -o "$BODY" "${BASE}/api/compliance/groups" || fail "compliance re-read failed"
PERCENT_AFTER=$(paste -d: <(numbers_for groupId "$BODY") <(numbers_for compliancePercent "$BODY") \
    | awk -F: -v g="$GROUP_ID" '$1 == g { print $2 }')
[ -n "${PERCENT_AFTER:-}" ] || fail "could not re-read compliance for group ${GROUP_ID}"

if [ "$PERCENT_AFTER" = "$PERCENT_BEFORE" ]; then
    fail "compliance for group ${GROUP_ID} did not change (${PERCENT_BEFORE}% -> ${PERCENT_AFTER}%)"
fi
pass "compliance for group ${GROUP_ID} moved ${PERCENT_BEFORE}% -> ${PERCENT_AFTER}%"

# 8. Leave the workspace as it was.
curl -s -b "$JAR" -o /dev/null -X DELETE "${BASE}/api/patch-assignments/${ASSIGNMENT_ID}"
pass "removed the test assignment again"

echo "PASS: Patchday smoke test complete"
