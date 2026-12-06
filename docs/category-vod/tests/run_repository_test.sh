#!/usr/bin/env bash
set -euo pipefail
# Actual LiveRepository/M3UParser; fake Android/API and an ephemeral localhost HTTP server.
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
SRC="$ROOT/app/src/main/java/com/streambd/iptv"
TEST="$ROOT/docs/category-vod/tests"
: "${OKHTTP_JAR:?Set OKHTTP_JAR to okhttp-4.12.0.jar}"
: "${OKIO_JAR:?Set OKIO_JAR to okio-jvm-3.6.0.jar}"
: "${JSON_JAR:?Set JSON_JAR to json-20231013.jar}"
: "${COROUTINES_JAR:?Set COROUTINES_JAR to coroutines-core-jvm-1.7.3.jar}"
KOTLINC=${KOTLINC:-kotlinc}
CP="$OKHTTP_JAR:$OKIO_JAR:$JSON_JAR:$COROUTINES_JAR"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
"$KOTLINC" -jvm-target 11 -cp "$CP" -include-runtime \
    "$TEST"/repo_stubs/*.kt "$SRC"/data/models/{Addon,Channel,LiveCategory,DrmConfig}.kt \
    "$SRC"/utils/{PlaylistSpec,M3UParser,WebSessionPolicy,WebVerificationSupport,OxooPortalHandler}.kt \
    "$SRC/data/repository/LiveRepository.kt" "$TEST/repository_test.kt" -d "$TMP/repo.jar"
java --add-modules jdk.httpserver -cp "$TMP/repo.jar:$CP" com.streambd.iptv.data.repository.Repository_testKt
