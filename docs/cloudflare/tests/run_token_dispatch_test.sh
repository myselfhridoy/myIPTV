#!/usr/bin/env bash
set -euo pipefail
# Tests the actual TokenParser with fake WebView/Android and no live network.
# Kotlin 1.9.22+, OkHttp 4.12.0, Okio 3.6.0, org.json 20231013,
# and kotlinx-coroutines-core-jvm 1.7.3 are required.
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
SRC="$ROOT/app/src/main/java/com/streambd/iptv"
TEST="$ROOT/docs/cloudflare/tests"
: "${OKHTTP_JAR:?Set OKHTTP_JAR to okhttp-4.12.0.jar}"
: "${OKIO_JAR:?Set OKIO_JAR to okio-jvm-3.6.0.jar}"
: "${JSON_JAR:?Set JSON_JAR to json-20231013.jar}"
: "${COROUTINES_JAR:?Set COROUTINES_JAR to kotlinx-coroutines-core-jvm-1.7.3.jar}"
KOTLINC=${KOTLINC:-kotlinc}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
CP="$OKHTTP_JAR:$OKIO_JAR:$JSON_JAR:$COROUTINES_JAR"
"$KOTLINC" -jvm-target 11 -cp "$CP" -include-runtime \
    "$TEST/compose_annotation_stub.kt" "$TEST/serialization_annotation_stub.kt" \
    "$TEST"/token_dispatch/*.kt \
    "$SRC/data/models/Channel.kt" "$SRC/data/models/Addon.kt" "$SRC/data/models/DrmConfig.kt" \
    "$SRC/utils/M3UParser.kt" "$SRC/utils/WebSessionPolicy.kt" \
    "$SRC/utils/WebVerificationSupport.kt" "$SRC/utils/TokenParser.kt" \
    -d "$TMP/tests.jar"
java -cp "$TMP/tests.jar:$CP" com.streambd.iptv.utils.TestKt
