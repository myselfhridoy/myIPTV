# Catalog Aggregation — Provider Catalogs on the Movies Screen

**Status:** implemented, pending on-device build verification.
**Scope:** Movies/VOD screen now shows shelves sourced from *other providers' catalogs* (built-in: Netflix Tudum Top 10; extensible: remote "catalog addons"). Titles are matched to TMDB; clicking a poster uses the **existing** TMDB details → VOD addon flow. **No provider video URLs are ever used.**

---

## Data flow

```
Provider catalog (titles only)
  ├─ built-in connector: Netflix Tudum Top 10 (SSR HTML parse)
  └─ remote catalog addon: QuickJS runs generateCatalog() → sb.catalog([...])
          │
          ▼
   CatalogManager  ── groups into CatalogRow(provider, section, items)
          │
          ▼
   TmdbCatalogMatcher ── TMDB search/multi + scoring (≥75) + poster required
          │                persistent cache: 30d positive / 7d negative
          ▼
   TmdbMedia rows → VodScreen shelves (same MediaRow pipeline as TMDB rows)
          │
          ▼
   Click → TmdbViewModel.selectMedia → TMDB_DETAILS → user's VOD addon → player
```

## Files

| File | Change |
|---|---|
| `app/src/main/java/com/streambd/iptv/data/catalog/CatalogManager.kt` | **new** — orchestration, Netflix built-in, addon registry, snapshots, row grouping |
| `app/src/main/java/com/streambd/iptv/data/catalog/TmdbCatalogMatcher.kt` | **new** — TMDB title matching + persistent caches + budget |
| `app/src/main/java/com/streambd/iptv/data/catalog/CatalogParser.kt` | **new** — pure JVM parsing/scoring (unit-testable) |
| `app/src/main/java/com/streambd/iptv/utils/QuickJsCatalogParser.kt` | **new** — QuickJS runtime for catalog addons (SSRF-safe fetch, storage, cookies, SDK v2) |
| `app/src/main/assets/addon_sdk_v2.js` | `sb.catalog()` helper added (items + rails passthrough) |
| `app/src/main/java/com/streambd/iptv/utils/RemoteConfigManager.kt` | `catalog_registry_url` key + `getCatalogRegistryUrl()` |
| `app/src/main/java/com/streambd/iptv/ui/viewmodels/TmdbViewModel.kt` | `catalogRows` StateFlow + `loadCatalog(context)` |
| `app/src/main/java/com/streambd/iptv/ui/screens/vod/VodScreen.kt` | catalog rows appended to `allMediaRows`; background load |
| `app/src/main/assets/addons/example_catalog.js` | **new** — example catalog addon |
| `docs/addon-v2/CATALOG_ADDON_GUIDE.md` | **new** — provider guide (Bengali) |

## Built-in provider: Netflix Tudum Top 10

- Source: `https://www.netflix.com/tudum/top10` — public SSR page, no API key, no bot wall (verified from sandbox: 200, parseable; `data.json` endpoints are dead/404).
- Parse: `<td class="title">…<button>NAME</button>` rows → 10 titles/week, English → reliable TMDB matching.
- Verified parser output against the live page: exactly the 10 current titles (Steps, Guarding Stars, The Mosquito Bowl, …, Insidious: Out of the Further).
- Fallback: on parse failure (layout change) or fetch failure, the last successful cache is served; empty cache → row hidden.

## Remote providers (catalog addons)

Registry (Firebase Remote Config key `catalog_registry_url`, plain URL) returns the same JSON shape as the VOD addon registry:

```json
[{ "id": "sonyliv_movies", "name": "SonyLIV Movies", "url": "https://…/sonyliv_movies.js", "enabled": true }]
```

Addon contract: define `generateCatalog(ctx)` (or `module.exports`/known globals), return `sb.catalog([...])`. Runtime injects SDK v2 + CryptoJS + SSRF-safe `sb.fetch` + per-addon storage/cookies. Max 3 concurrent addon runs, 60s timeout each.

**Why this shape:** adding a provider needs no app update — push a JS file + registry entry. Cloudflare-protected providers (Hoichoi) can later be handled by a connector that runs inside a WebView cookie session; the addon interface is the same.

## Matching & safety rules

- TMDB `search/multi` per title; score = title similarity (exact 100 / prefix 70 / contains 55 / token-overlap 40–60) ± type (match +25, mismatch −40) ± year (0y +20 … >2y −25).
- Match accepted only at score ≥ 75 **and** poster exists (no poster-less tiles; wrong match is worse than none).
- Budget: ≤ 60 searches per cold load, 120ms spacing; ≤ 25 tiles per shelf; per-shelf dedup by TMDB id.
- Caches (SharedPreferences): raw catalog snapshot 6h; positive matches 30d; negative matches 7d. Re-opens of the Movies screen are instant (cache-only fast path, zero network).
- Failure isolation: every provider runs inside `runCatching`; a dead provider hides only its own rows. TMDB rows render first and never wait.

## Provider feasibility (probed 2026-12-03)

| Provider | Verdict |
|---|---|
| Netflix (tudum top10) | ✅ built-in, stable |
| Hoichoi | ⚠️ Cloudflare 403 on `/api/catalog`; mobile API variant needed later |
| SonyLIV | ⚠️ unreachable from sandbox (HTTP 000); needs device-side verification / WebView connector |
| Prime Video | not probed; no public catalog endpoint known |

## Verification done

- Netflix parser: JS port tested against the live 809KB page → 10/10 titles, entity decoding OK.
- SDK: `node --check` + regression test (sb surface, `sb.catalog` shapes incl. rails passthrough, `sb.live`/`sb.emit` unchanged) → PASS.
- Runtime wrapper simulation (node vm): addon → fetch → storage cache → second run cache-hit → PASS.
- Kotlin: brace/paren balance + cross-symbol checks (API signatures, model fields, imports) → PASS. Gradle build must be run on the dev machine (no Android SDK in this sandbox).

## On-device checklist

1. Build & install; open Movies — "Netflix Top 10" shelf should appear after first load (~seconds; first cold load does up to 10 TMDB searches).
2. Re-open Movies — shelf appears instantly (cache path).
3. Logcat filters: `CatalogManager`, `TmdbCatalogMatcher`, `QuickJsCatalog`.
4. Set `catalog_registry_url` in Firebase Console + upload a test addon → shelf appears without app update.
5. Click a Netflix title → TMDB details → your addon's sources play (unchanged flow).