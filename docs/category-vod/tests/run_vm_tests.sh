#!/usr/bin/env bash
set -euo pipefail
# Uses the real MainViewModel/TmdbViewModel with fake Android, services and lifecycle.
# Kotlin 1.9.22+, coroutines-core-jvm 1.7.3 and coroutines-test-jvm 1.7.3.
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
SRC="$ROOT/app/src/main/java/com/streambd/iptv"
TEST="$ROOT/docs/category-vod/tests"
: "${COROUTINES_JAR:?Set COROUTINES_JAR to kotlinx-coroutines-core-jvm-1.7.3.jar}"
: "${COROUTINES_TEST_JAR:?Set COROUTINES_TEST_JAR to kotlinx-coroutines-test-jvm-1.7.3.jar}"
KOTLINC=${KOTLINC:-kotlinc}
CP="$COROUTINES_JAR:$COROUTINES_TEST_JAR"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
"$KOTLINC" -jvm-target 11 -cp "$CP" -include-runtime \
    "$TEST"/live_stubs/*.kt \
    "$SRC"/data/models/{Addon,Channel,LiveCategory,DrmConfig}.kt \
    "$SRC"/ui/viewmodels/{PlayerListContext,MainViewModel}.kt \
    "$TEST/live_test.kt" "$TEST/sync_vm_test.kt" -d "$TMP/live.jar"
java -cp "$TMP/live.jar:$CP" com.streambd.iptv.ui.viewmodels.Live_testKt
java -cp "$TMP/live.jar:$CP" com.streambd.iptv.ui.viewmodels.Sync_vm_testKt
"$KOTLINC" -jvm-target 11 -cp "$CP" -include-runtime \
    "$TEST"/tmdb_stubs/*.kt "$SRC/ui/viewmodels/TmdbViewModel.kt" \
    "$TEST/tmdb_test.kt" -d "$TMP/tmdb.jar"
java -cp "$TMP/tmdb.jar:$CP" com.streambd.iptv.ui.viewmodels.Tmdb_testKt
