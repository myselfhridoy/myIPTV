#!/usr/bin/env bash
set -euo pipefail
# Uses the real LivePlayerViewModel with a fake resolver/Android environment.
# Kotlin 1.9.22+, kotlinx-coroutines-core-jvm 1.7.3 and
# kotlinx-coroutines-test-jvm 1.7.3 are required.
# Example:
#   KOTLINC=/path/kotlinc COROUTINES_JAR=/path/core.jar \
#   COROUTINES_TEST_JAR=/path/test.jar bash docs/cloudflare/tests/run_live_vm_test.sh
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
: "${COROUTINES_JAR:?Set COROUTINES_JAR to kotlinx-coroutines-core-jvm-1.7.3.jar}"
: "${COROUTINES_TEST_JAR:?Set COROUTINES_TEST_JAR to kotlinx-coroutines-test-jvm-1.7.3.jar}"
KOTLINC=${KOTLINC:-kotlinc}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
CP="$COROUTINES_JAR:$COROUTINES_TEST_JAR"
"$KOTLINC" -jvm-target 11 -cp "$CP" -include-runtime \
    "$ROOT"/docs/cloudflare/tests/live_vm/*.kt \
    "$ROOT/app/src/main/java/com/streambd/iptv/ui/viewmodels/LivePlayerViewModel.kt" \
    -d "$TMP/tests.jar"
java -cp "$TMP/tests.jar:$CP" com.streambd.iptv.ui.viewmodels.TestKt
