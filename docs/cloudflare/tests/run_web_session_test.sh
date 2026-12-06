#!/usr/bin/env bash
set -euo pipefail
# Kotlin 1.9.22+ and OkHttp 4.12.0, Okio 3.6.0, org.json 20231013 jars.
# Example:
#   KOTLINC=/tmp/kotlinc_new/bin/kotlinc \
#   OKHTTP_JAR=/path/okhttp.jar OKIO_JAR=/path/okio.jar JSON_JAR=/path/json.jar \
#   bash docs/cloudflare/tests/run_web_session_test.sh
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
SRC="$ROOT/app/src/main/java/com/streambd/iptv"
TEST="$ROOT/docs/cloudflare/tests"
: "${OKHTTP_JAR:?Set OKHTTP_JAR to okhttp-4.12.0.jar}"
: "${OKIO_JAR:?Set OKIO_JAR to okio-jvm-3.6.0.jar}"
: "${JSON_JAR:?Set JSON_JAR to json-20231013.jar}"
KOTLINC=${KOTLINC:-kotlinc}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
CP="$OKHTTP_JAR:$OKIO_JAR:$JSON_JAR"
"$KOTLINC" -jvm-target 11 -cp "$CP" -include-runtime \
    "$TEST/compose_annotation_stub.kt" "$TEST/serialization_annotation_stub.kt" \
    "$SRC/data/models/Channel.kt" "$SRC/data/models/Addon.kt" "$SRC/data/models/DrmConfig.kt" \
    "$SRC/utils/M3UParser.kt" "$SRC/utils/WebSessionPolicy.kt" "$SRC/utils/WebVerificationSupport.kt" \
    "$TEST/WebSessionPolicyTest.kt" -d "$TMP/tests.jar"
java --add-modules jdk.httpserver -cp "$TMP/tests.jar:$CP" com.streambd.iptv.utils.WebSessionPolicyTestKt
