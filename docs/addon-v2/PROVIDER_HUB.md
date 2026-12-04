# Provider Hub — "Unlimited Entertainment"

Provider-logo hub on the Movies screen + per-provider catalog screens, modelled
after the reference OTT-aggregator UI (circular brand badges with a cyan
"Exclusive" pill, heading "Unlimited Entertainment").

## User flow

1. **Movies screen** → "Unlimited Entertainment" section at the top
   (mobile: first item of the LazyColumn; TV: above the hero row).
2. Tap a provider badge → **ProviderCatalogScreen** (route `provider_catalog`).
3. The screen shows that provider's catalog in its own category shelves:
   **"X Movies"** and **"X Series"**.
4. Tap any poster → the *existing* path, unchanged:
   `selectMedia → Routes.TMDB_DETAILS` → for series the normal TMDB
   season/episode selector → addon source selection → playback.

## Content-sourcing rule (standing constraint)

**Provider sites supply TITLE METADATA ONLY.** No provider VOD/stream URL is
ever fetched or played. Posters come from the JustWatch CDN (metadata image),
and playback is always resolved through TMDB + the user's own installed
addons — exactly like every other row in the app.

## Data source

JustWatch public SSR pages (no API key, no login):

- `https://www.justwatch.com/in/provider/<slug>/movies`
- `https://www.justwatch.com/in/provider/<slug>/tv-shows`

Each page embeds its full state in a flattened JSON payload
(`<script id="__NUXT_DATA__">`). `JustWatchProviderParser` derefs that payload
and extracts per title: **title, release year, type** (movie/series).

### TMDB mapping (important)

JustWatch's `objectId` is an **internal id** (e.g. `ts4`, `tm2896123`) — it is
**NOT** a TMDB id. (Proof: JustWatch `ts4` = "Breaking Bad", but TMDB id 4 is
"The Amazing Mrs Pritchard"; TMDB's Breaking Bad is 1396.) Using it for the
details screen opens the wrong title and breaks season/episode data.

So catalog titles are mapped to real TMDB ids through
`TmdbCatalogMatcher` (title + year + type → `searchMulti` → scored match →
persistent cache; provider loads use a budget of 100 searches, 60 ms delay).
The resulting `TmdbMedia` carries the real TMDB id + TMDB poster, so the
existing TMDB details screen — seasons, episodes, addon source selection —
works unchanged. Titles that miss the match threshold are skipped for that
load and retried on the next open (progressive fill-in).

Parsed results are cached in `provider_catalog_prefs` for **6 hours**
(per provider), so reopening a provider is instant and offline-tolerant.

## Provider registry

`ProviderCatalogManager.PROVIDERS` (live first, then "coming soon"):

| id | name | JustWatch slug | state |
|----|------|----------------|-------|
| hoichoi | hoichoi | `hoichoi` | live |
| sonyliv | SonyLIV | `sony-liv` | live |
| lionsgate | Lionsgate Play | `lionsgate-play` | live |
| epicon | EpicOn | `epic-on` | live |
| netflix | Netflix | `netflix` | live |
| primevideo | Prime Video | `amazon-prime-video` | live |
| zee5 | ZEE5 | `zee5` | live |
| jiohotstar | JioHotstar | `jiohotstar` | live |
| catchplay | Catchplay+ | — | soon |
| erosnow | Eros Now | — | soon |
| bongo | Bongo | — | soon |
| shemaroom | ShemarooMe | — | soon |
| klikk | KLiKK | — | soon |

Badges are drawn with brand-approximating gradients + short labels
(`badgeText`, `gradStart`/`gradEnd`). To use real logo images later, drop PNGs
into `app/src/main/assets/` and swap the badge `Box` for an `Image` — the
registry fields are already per-provider.

### Adding a provider

Add one `ProviderDef(...)` entry to `PROVIDERS` with its JustWatch slug
(check `https://www.justwatch.com/in/provider/<slug>` returns 200). Nothing
else changes — the catalog screen, caching and click path are generic.

## Files

- `data/catalog/JustWatchProviderParser.kt` — pure-JVM payload parser
- `data/catalog/ProviderCatalogManager.kt` — registry + fetch + cache + rows
- `ui/screens/providers/ProviderCatalogScreen.kt` — hub section + catalog screen
- `ui/viewmodels/TmdbViewModel.kt` — `selectProvider` / `loadProviderCatalog`
- `ui/screens/vod/VodScreen.kt` — hub section placement (mobile + TV)
- `ui/navigation/AppNavigation.kt` — `Routes.PROVIDER_CATALOG`
- `data/models/TmdbModels.kt` — optional `jw_poster` field (external poster URL)

## Note on the old catalog shelves

The previous in-Movies-screen catalog shelves (Netflix Top 10 + catalog-addon
rows) were removed per user feedback — the provider hub replaces that UX. The
underlying engine (`CatalogManager`, `TmdbCatalogMatcher`, catalog addons via
`catalog_registry_url`) remains in the codebase and still compiles; it can be
re-wired later if addon catalogs should appear somewhere again.