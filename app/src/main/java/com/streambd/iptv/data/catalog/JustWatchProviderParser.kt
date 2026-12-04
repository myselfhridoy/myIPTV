package com.streambd.iptv.data.catalog

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure-JVM parser for JustWatch provider pages.
 *
 * JustWatch SSR pages embed the full page state in a flattened JSON payload
 * (`<script type="application/json" id="__NUXT_DATA__">`). Every object value
 * inside that payload is an index (reference) into the top-level array, so a
 * small deref loop recovers the real values.
 *
 * From each `Movie:tm<id>` / `Show:ts<id>` cache entry we extract:
 *  • objectId  → the real TMDB id (JustWatch keys movies/shows by TMDB id)
 *  • content.title / originalReleaseYear
 *  • content.posterUrl template → https://images.justwatch.com/poster/.../s332/....jpeg
 *  • content.scoring.tmdbScore
 *
 * Metadata ONLY — no provider stream/VOD URLs are ever touched. The app resolves
 * playback through TMDB + the user's own installed addons.
 */
object JustWatchProviderParser {

    data class JwTitle(
        val tmdbId: Int,
        val title: String,
        val year: Int? = null,
        val posterUrl: String? = null,
        val score: Double? = null,
        val isShow: Boolean = false
    )

    private const val POSTER_BASE = "https://images.justwatch.com"
    private const val POSTER_PROFILE = "s332"
    private const val POSTER_FORMAT = "jpeg"
    private const val MAX_DEPTH = 6

    private val PAYLOAD_REGEX =
        Regex("<script type=\"application/json\"[^>]*id=\"__NUXT_DATA__\">(.*?)</script>", RegexOption.DOT_MATCHES_ALL)

    /** Extract the raw `__NUXT_DATA__` JSON array text from a JustWatch HTML page. */
    fun extractPayloadJson(html: String): String? {
        val m = PAYLOAD_REGEX.find(html) ?: return null
        return m.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    /** Parse one provider page (movies or tv-shows subpage) into titles. */
    fun parseTitles(html: String?): List<JwTitle> {
        if (html.isNullOrBlank()) return emptyList()
        val json = extractPayloadJson(html) ?: return emptyList()
        return runCatching { parseTitlesFromPayload(json) }.getOrElse { emptyList() }
    }

    /** Parse an already-extracted `__NUXT_DATA__` payload. */
    fun parseTitlesFromPayload(payloadJson: String): List<JwTitle> {
        val arr = JSONArray(payloadJson)
        val out = LinkedHashMap<Int, JwTitle>()

        for (i in 0 until arr.length()) {
            val el = arr.opt(i) as? JSONObject ?: continue
            val keys = el.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val isShow = key.startsWith("Show:ts")
                if (!isShow && !key.startsWith("Movie:tm")) continue

                val movie = deref(arr, el.opt(key)) as? JSONObject ?: continue
                val contentKey = movie.keys().asSequence().firstOrNull { it.startsWith("content(") }
                    ?: continue
                val content = deref(arr, movie.opt(contentKey)) as? JSONObject ?: continue

                val title = (deref(arr, content.opt("title")) as? String)?.trim().orEmpty()
                if (title.isEmpty()) continue

                val tmdbId = toInt(deref(arr, movie.opt("objectId"))) ?: continue
                val year = toInt(deref(arr, content.opt("originalReleaseYear")))?.takeIf { it in 1900..2100 }

                val posterTmpl = (deref(arr, content.opt("posterUrl")) as? String).orEmpty()
                val posterUrl = if (posterTmpl.isBlank()) {
                    null
                } else {
                    POSTER_BASE + posterTmpl
                        .replace("{profile}", POSTER_PROFILE)
                        .replace("{format}", POSTER_FORMAT)
                }

                var score: Double? = null
                val scoring = deref(arr, content.opt("scoring")) as? JSONObject
                if (scoring != null) {
                    score = (deref(arr, scoring.opt("tmdbScore")) as? Number)?.toDouble()
                }

                out.putIfAbsent(
                    tmdbId,
                    JwTitle(
                        tmdbId = tmdbId,
                        title = title,
                        year = year,
                        posterUrl = posterUrl,
                        score = score,
                        isShow = isShow
                    )
                )
            }
        }
        return out.values.toList()
    }

    /**
     * Follow flattened-payload references. A value that is an [Int] is an index
     * into [arr]; `["ShallowReactive", n]` / `["Reactive", n]` wrappers are
     * unwrapped (their inner value is a reference again).
     *
     * IMPORTANT: an [Int] element *reached through* a reference is a LITERAL
     * value (e.g. objectId 2890938, year 2026) — it must NOT be re-resolved as
     * another index. Only the first Int hop dereferences; wrappers may re-arm
     * the reference flag. Objects/arrays/primitives are returned as-is (callers
     * drill in with further `deref` calls), keeping the walk shallow and
     * cycle-proof.
     */
    private fun deref(arr: JSONArray, value: Any?): Any? {
        var cur: Any? = value
        var isRef = true
        var hops = 0
        while (hops < MAX_DEPTH) {
            when (cur) {
                is Int -> {
                    if (!isRef) return cur // literal int reached via a reference
                    if (cur !in 0 until arr.length()) return null
                    cur = arr.opt(cur)
                    isRef = false
                    hops++
                }
                is JSONArray -> {
                    if (cur.length() == 2 &&
                        (cur.opt(0) == "ShallowReactive" || cur.opt(0) == "Reactive")
                    ) {
                        cur = cur.opt(1)
                        isRef = true
                        hops++
                    } else {
                        return cur
                    }
                }
                else -> return cur
            }
        }
        return cur
    }

    private fun toInt(v: Any?): Int? = when (v) {
        is Number -> v.toInt()
        is String -> v.toIntOrNull()
        else -> null
    }
}