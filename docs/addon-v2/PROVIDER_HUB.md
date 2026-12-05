# Provider Hub — "Unlimited Entertainment"

Provider-logo hub on the Movies screen + per-provider catalog screens, modelled
after the reference OTT-aggregator UI (circular brand badges with a cyan
"Exclusive" pill, heading "Unlimited Entertainment").

## User flow

1. **Movies screen** → "Unlimited Entertainment" section directly below the
   hero slider on both mobile and TV.
2. Tap a provider badge → **ProviderCatalogScreen** (route `provider_catalog`).
3. The screen shows that provider's catalog in its own category shelves:
   **"X Movies"** and **"X Series"**.
4. Tap any poster → the *existing* path, unchanged:
   `selectMedia → Routes.TMDB_DETAILS` → for series the normal TMDB
   season/episode selector → addon source selection → playback.

## Content-sourcing rule (standing constraint)

**Provider sites supply TITLE METADATA ONLY.** No provider VOD/stream URL is
ever fetched or played. Posters come from TMDB (or the JustWatch CDN for
scraped titles), and playback is always resolved through TMDB + the user's own
installed addons — exactly like every other row in the app.

## Data source

Two complementary sources, fetched in parallel per provider:

### 1. TMDB discover (PRIMARY)

`GET /discover/movie|tv?with_watch_providers=<tmdbId>&watch_region=<region>&sort_by=popularity.desc&page=N`

- Results carry **real TMDB ids** — no matching step, no score threshold, no
  lost titles. Posters/genres/dates come straight from TMDB.
- Up to 500 pages (20 titles each) per type are paginable — thousands of
  titles for the big services (Netflix ≈ 8 200, Prime ≈ 6 600, JioHotstar
  ≈ 6 900, ZEE5 ≈ 3 400, Catchplay ≈ 4 600, SonyLIV ≈ 1 400 …).
- `genre_ids` are mapped to names with the static TMDB genre tables in
  `ProviderCatalogManager` (movie + TV maps), so genre rails keep working.
- Endpoints: `TmdbApiService.discoverMoviesByProvider` /
  `discoverTvByProvider` (kotlinx converter, `ignoreUnknownKeys`).

### 2. JustWatch SSR pages (SUPPLEMENT)

`https://www.justwatch.com/in/provider/<slug>/movies|tv-shows` (+ `?page=N`)

Covers titles TMDB does not flag as available on the provider (regional
originals etc.). Each page embeds its full state in a flattened JSON payload
(`<script id="__NUXT_DATA__">`); `JustWatchProviderParser` derefs it and
extracts **title, release year, type** per title. Only ~38 fresh titles per
page survive dedup, capped at `MAX_JW_PAGES = 25`.

### TMDB mapping (important)

JustWatch's `objectId` is an **internal id** (e.g. `ts4`, `tm2896123`) — it is
**NOT** a TMDB id. (Proof: JustWatch `ts4` = "Breaking Bad", but TMDB id 4 is
"The Amazing Mrs Pritchard"; TMDB's Breaking Bad is 1396.) So scraped JustWatch
titles are mapped to real TMDB ids through `TmdbCatalogMatcher` (title + year +
type → `searchMulti` → scored match → persistent cache; budget 100 searches,
60 ms delay). TMDB-discover titles skip this step entirely. Both land in
`Session.matched` keyed by TMDB id (`putIfAbsent`), so duplicates between the
two sources are impossible by construction.

Parsed JustWatch results are cached in `provider_catalog_prefs` for **6 hours**
(per provider); TMDB discover is always fetched fresh (it is one cheap call).

## Provider registry

`ProviderCatalogManager.PROVIDERS` — display order approved by the user; all
tiles are live (no "coming soon" tiles):

| # | id | name | TMDB provider id | JustWatch slug |
|---|----|------|------------------|----------------|
| 1 | netflix | Netflix | 8 | `netflix` |
| 2 | primevideo | Prime Video | 119 | `amazon-prime-video` |
| 3 | sonyliv | SonyLIV | 237 | `sony-liv` |
| 4 | jiohotstar | JioHotstar | 2336 | `jiohotstar` |
| 5 | zee5 | ZEE5 | 232 | `zee5` |
| 6 | hoichoi | hoichoi | 315 | `hoichoi` |
| 7 | shemaroom | ShemarooMe | 474 (movies only — TMDB lists no TV) | — |
| 8 | erosnow | Eros Now | 2059 (Eros Now Select Apple TV channel, IN) | — |
| 9 | lionsgate | Lionsgate Play | 561 | `lionsgate-play` |
| 10 | epicon | EpicOn | 476 | `epic-on` |
| 11 | catchplay | Catchplay+ | 159 (region TW) | — |

TMDB ids were verified against the live region provider lists
(`/watch/providers/movie|tv?watch_region=IN|TW`). Bongo and KLiKK were removed
per user request (they exist on neither TMDB nor JustWatch).

Badges are drawn with brand-approximating gradients + short labels
(`badgeText`, `gradStart`/`gradEnd`) when no logo asset exists.

### Adding a provider

Add one `ProviderDef(...)` entry to `PROVIDERS`:
- `tmdbId` — from `https://api.themoviedb.org/3/watch/providers/movie?watch_region=<r>`
  (best source: real ids, huge catalogs, zero matching);
- `jwSlug` — optional JustWatch supplement (check
  `https://www.justwatch.com/in/provider/<slug>` returns 200).

Nothing else changes — the catalog screen, caching and click path are generic.

## Files

- `data/catalog/JustWatchProviderParser.kt` — pure-JVM payload parser
- `data/catalog/ProviderCatalogManager.kt` — registry + fetch + cache + rows
- `ui/screens/providers/ProviderCatalogScreen.kt` — hub section + catalog screen
- `ui/viewmodels/TmdbViewModel.kt` — `selectProvider` / `loadProviderCatalog`
- `ui/screens/vod/VodScreen.kt` — hub section placement (mobile + TV)
- `ui/navigation/AppNavigation.kt` — `Routes.PROVIDER_CATALOG`
- `data/models/TmdbModels.kt` — optional `jw_poster` field (external poster URL)

## Progressive loading + See All (fast first paint)

1. **First paint is TMDB-driven**: `startSession` fetches TMDB discover page 1
   (movies + shows in parallel) *and* JustWatch page 1 at the same time. After
   these requests finish, real-ID TMDB rows render before the JustWatch titles
   stream through `TmdbCatalogMatcher` (concurrent search chunks, 60 ms delay,
   rows emitted after each match).
2. Shelves (rails) show up to `ROW_CAP = 60` posters + a **"See All"** action.
3. See All opens a grid backed by `CatalogRow.fullItems` — the **uncapped**
   list — so scrolling never hits a 60-title wall. Near the end,
   `loadMoreProviderCatalog` → `continueSession` fetches the next TMDB pages
   for movies and shows. TMDB rows are emitted before supplementary matching,
   even if JustWatch titles are still queued. Another JustWatch page is fetched
   when the queue is empty (`/movies?page=N` + `/tv-shows?page=N`, capped at
   `MAX_JW_PAGES = 25`); TMDB pages are capped at the API's 500-page limit.
   The grid observes the visible position, loading state, and a page-completion
   revision. It prefetches near the end and automatically checks again when a
   page completes, even if it had no matching posters for the open genre. Only
   one request runs at a time; the initial session finishes before pagination
   begins. A compact, centered indicator replaces loading and scroll-prompt
   text; a small title count appears after all sources finish. Failed TMDB
   pages and interrupted matching batches remain retryable; errors pause
   auto-retry and offer a Retry button.

Movies and shows are **interleaved** in the JustWatch item list, so every page
slice carries both types — the Series row appears on the first load, not only
after paging. TMDB pages are per-type by endpoint, so both rows fill from
page 1.

Session state (items, cursors, per-source done flags, matched map) lives in
`ProviderCatalogManager.sessions`, keyed by provider id.

## Categories beyond Movies/Series

`buildRows` emits, in order: **Movies**, **Series**, **New & Upcoming**
(year ≥ current year), then genre rails (min 4 titles each). Genre names come
from the TMDB `genre_ids` (static movie/TV maps) for discover titles, and from
the JustWatch payload (`Genre:*` objects → `translation({"language":"en"})`)
for scraped titles.

**Genre rails are sticky**: each rebuild's top-3 movie / top-2 series genres
join the session's sticky sets once they reach the min count (max 6 per type),
and every sticky genre keeps its rail thereafter, ordered by current count.
Counts only grow, so rail keys never vanish mid-browse — an open "See All"
grid can't be orphaned by re-sorting, and sections stay findable. As a second
safety net, `ProviderCatalogScreen` holds the opened row (`heldRow`), so the
grid only closes on an explicit back press.

## Logos

All **11** provider logos are bundled in `app/src/main/assets/logos/<id>.png`
(332×332, circle-cropped by the badge):

- **9 JustWatch icons** (`images.justwatch.com/icon/<iconId>/s332/<name>.png`):
  netflix, primevideo, sonyliv, hoichoi, lionsgate, epicon, zee5, jiohotstar,
  plus catchplay (`6919820`, from the SG provider page).
- **Official brand assets**: erosnow (erosnow.com app icon), shemaroom
  (ShemarooMe Play Store icon).

If a file is missing, the badge falls back to the brand gradient + short
label. Add a provider's logo by dropping `<id>.png` next to the others — no
code change needed.

## Playback (source) speed

`QuickJsAddonManager` resolves addons concurrently: the QuickJS semaphore was
raised 2 → 4 and the per-addon execution timeout cut 180 s → 45 s, so a hung
addon no longer blocks the others (or the spinner) for three minutes. Sources
still stream into the UI per addon as they arrive.

## Note on the old catalog shelves

The previous in-Movies-screen catalog shelves (Netflix Top 10 + catalog-addon
rows) were removed per user feedback — the provider hub replaces that UX. The
underlying engine (`CatalogManager`, `TmdbCatalogMatcher`, catalog addons via
`catalog_registry_url`) remains in the codebase and still compiles; it can be
re-wired later if addon catalogs should appear somewhere again.