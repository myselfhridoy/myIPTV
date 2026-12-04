package com.streambd.iptv.data.catalog

/**
 * Pure parsing helpers (no Android deps) — unit-testable on the JVM.
 * Kept separate from CatalogManager so parser logic can be verified
 * without an Android device.
 */
object CatalogParser {

    fun decodeHtmlEntities(s: String): String {
        var out = s
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { codePointToString(it) } ?: m.value
        }
        out = Regex("&#(\\d+);").replace(out) { m ->
            m.groupValues[1].toLongOrNull()?.let { codePointToString(it.toInt()) } ?: m.value
        }
        out = out.replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'")
            .replace("&lt;", "<").replace("&gt;", ">")
        out = out.replace("&amp;", "&")
        return out
    }

    private fun codePointToString(cp: Int): String =
        if (cp in 32..0x10FFFF && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else ""

    /**
     * Parses the Netflix Tudum Top 10 SSR page.
     * Row markup: <td class="title" ...><span class="rank">01</span><img .../><button>Show Name</button></td>
     */
    fun parseNetflixTop10Names(html: String): List<String> {
        val rowRegex = Regex("""<td\s+class="title"[^>]*>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL)
        val nameRegex = Regex("""<button>(.*?)</button>""", RegexOption.DOT_MATCHES_ALL)
        val out = LinkedHashSet<String>()
        for (rowMatch in rowRegex.findAll(html)) {
            val nameMatch = nameRegex.find(rowMatch.groupValues[1]) ?: continue
            val name = decodeHtmlEntities(nameMatch.groupValues[1]).trim()
            if (name.isNotBlank() && name.length <= 120) out += name
            if (out.size >= 20) break
        }
        return out.toList()
    }

    /**
     * Title similarity scoring used by the TMDB matcher.
     * Returns 0..~145; >= 75 is considered a match by the caller.
     */
    fun scoreMatch(
        providerTitle: String,
        originalTitle: String?,
        providerYear: Int?,
        providerType: String?,
        tmdbTitle: String,
        tmdbType: String,
        tmdbYear: Int?
    ): Int {
        val title = norm(providerTitle)
        val origTitle = originalTitle?.let { norm(it) }
        val rTitle = norm(tmdbTitle)
        if (rTitle.isEmpty() || title.isEmpty()) return 0

        var s = 0
        val origMatch = origTitle != null && rTitle == origTitle
        when {
            rTitle == title || origMatch -> s += 100
            rTitle.startsWith(title) || (origTitle != null && rTitle.startsWith(origTitle)) -> s += 70
            title.length >= 4 && rTitle.contains(title) -> s += 55
            else -> {
                val tTokens = title.split(' ').filter { it.length > 2 }.toSet()
                val rTokens = rTitle.split(' ').filter { it.length > 2 }.toSet()
                if (tTokens.isNotEmpty() && rTokens.isNotEmpty()) {
                    val inter = tTokens.intersect(rTokens).size.toDouble()
                    val unionMax = maxOf(tTokens.size, rTokens.size).toDouble()
                    val j = inter / unionMax
                    if (j >= 0.99) s += 60 else if (j >= 0.6) s += 40
                }
            }
        }
        if (s == 0) return 0

        if (!providerType.isNullOrBlank()) {
            if (tmdbType == providerType) s += 25 else s -= 40
        } else if (tmdbType == "movie" || tmdbType == "tv") {
            s += 10
        }

        val rYear = tmdbYear
        if (providerYear != null && rYear != null) {
            val dy = kotlin.math.abs(providerYear - rYear)
            s += when {
                dy == 0 -> 20
                dy <= 1 -> 15
                dy <= 2 -> 8
                else -> -25
            }
        }
        return s
    }

    fun norm(s: String): String {
        return s.lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9\\u0980-\\u09FF ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removePrefix("the ")
    }
}