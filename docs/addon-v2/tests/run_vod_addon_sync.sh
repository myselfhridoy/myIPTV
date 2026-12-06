#!/usr/bin/env bash
# Standalone JVM check of the production VOD registry/cache and HTTP adapter.
# Requires Kotlin 1.9.22 and local jars for Gson 2.10.1, OkHttp 4.12.0,
# Okio 3.6.0 and kotlinx-coroutines-core-jvm 1.7.3. No Android SDK needed.
set -euo pipefail

: "${GSON_JAR:?Set GSON_JAR to the gson jar}"
: "${OKHTTP_JAR:?Set OKHTTP_JAR to the okhttp jar}"
: "${OKIO_JAR:?Set OKIO_JAR to the okio-jvm jar}"
: "${COROUTINES_JAR:?Set COROUTINES_JAR to the coroutines-core-jvm jar}"
KOTLINC=${KOTLINC:-kotlinc}
KOTLIN=${KOTLIN:-kotlin}
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

# The model annotations are Android/serialization metadata only; the code
# under test, Gson, OkHttp, coroutines and HTTP callbacks are real JVM code.
cat > "$TMP/compose.kt" <<'STUB'
package androidx.compose.runtime
@Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY, AnnotationTarget.VALUE_PARAMETER)
annotation class Immutable
STUB
cat > "$TMP/serialization.kt" <<'STUB'
package kotlinx.serialization
@Target(AnnotationTarget.CLASS)
annotation class Serializable
STUB

CP="$GSON_JAR:$OKHTTP_JAR:$OKIO_JAR:$COROUTINES_JAR"
"$KOTLINC" -jvm-target 11 -cp "$CP" \
    "$TMP/compose.kt" "$TMP/serialization.kt" \
    "$ROOT/app/src/main/java/com/streambd/iptv/data/models/Addon.kt" \
    "$ROOT/app/src/main/java/com/streambd/iptv/data/models/DrmConfig.kt" \
    "$ROOT/app/src/main/java/com/streambd/iptv/utils/VodAddonStore.kt" \
    "$ROOT/docs/addon-v2/tests/test_vod_addon_sync.kt" -d "$TMP/classes"
"$KOTLIN" -cp "$TMP/classes:$CP" com.streambd.iptv.utils.Test_vod_addon_syncKt
