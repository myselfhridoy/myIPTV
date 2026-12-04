# Catalog Addon SDK — Provider Catalogs (সব প্রোভাইডার গাইড)

## কী এই ফিচার

Movies স্ক্রিনে এখন **অন্যান্য প্রোভাইডারের ক্যাটালগ** (Netflix Top 10 সহ future providers) দেখায়। প্রতিটি টাইটেল **TMDB-তে ম্যাচ** হয়, তাই ক্লিক করলে আগের মতোই TMDB details → আপনার নিজের VOD addon থেকে source আসে। প্রোভাইডারের কোনো ভিডিও/স্ট্রিম URL ব্যবহার হয় **না** — শুধু title metadata আসে।

```
Provider catalog (title list) ──► TMDB search/multi ──► matched TmdbMedia
                                                            │
Existing flow ◄─────────────────────────────────────────────┘
(click → TMDB details → addon source selection → player)
```

## Architecture

| Layer | File | Duty |
|---|---|---|
| Manager | `data/catalog/CatalogManager.kt` | সোর্স থেকে raw title সংগ্রহ + row grouping + caching |
| Matcher | `data/catalog/TmdbCatalogMatcher.kt` | title → TMDB id ম্যাচিং (persistent cache সহ) |
| Parser | `data/catalog/CatalogParser.kt` | pure JVM: Netflix HTML parse + score logic |
| JS runtime | `utils/QuickJsCatalogParser.kt` | catalog addon গুলো QuickJS-এ চালানো |
| SDK | `assets/addon_sdk_v2.js` | `sb.catalog()` helper |
| UI | `ui/screens/vod/VodScreen.kt` + `ui/viewmodels/TmdbViewModel.kt` | shelf row হিসেবে দেখানো |

## Built-in provider: Netflix Top 10

- Source: `https://www.netflix.com/tudum/top10` (public SSR page, কোনো API key/Cloudflare নেই)
- প্রতি সপ্তাহে আপডেট হয়; app ৬ ঘণ্টা পরপর auto-refresh করে
- টাইটেলগুলো English-এ থাকে → TMDB ম্যাচিং নির্ভরযোগ্য
- এটা "official" Netflix data না, Tudum fan page — তবুও public, stable, legal (শুধু title list)

## নতুন প্রোভাইডার যোগ করার ২টি উপায়

### উপায় ১: Built-in connector (app repo-তে.coading)

কোনো addon ছাড়াই সরাসরি Kotlin code-তে provider যোগ করতে:

1. `CatalogManager.kt`-এ নতুন private suspend fun লিখুন (উদাহরণ: `netflixTop10Items`)
2. প্রতিটি টাইটেলের জন্য `CatalogItem(title, ..., providerKey = "my_provider", providerName = "My Provider")` return করুন
3. `loadCatalogRows()`-এর `async { runCatching { ... } }` তালিকায় নতুন connector যোগ করুন

**যেসব provider সহজে built-in করা যায়:**
- Server-rendered HTML পেজ আছে (Netflix Tudum-এর মতো)
- কোনো bot-protection নেই (Cloudflare/DATADome নেই)
- Public URL direct access করা যায়

**যেসব কঠিন:**
- Cloudflare challenge আছে (Hoichoi)
- Mobile API variant লাগে (SonyLIV)
- JavaScript-heavy SPA (Prime Video)

### উপায় ২: Catalog addon (registry-driven, no app update needed)

আরও সহজ — শুধু একটা JS লিখে registry-তে যোগ করুন, app auto-update করবে।

#### ধাপ ১: Addon JS লিখুন

```javascript
// my_catalog.js
async function generateCatalog(ctx) {
    // Provider site থেকে data fetch করুন
    const html = await sb.text('https://example.com/top-movies');
    
    // Title গুলো parse করুন (regex, DOM parser, API response — যেকোনোভাবে)
    const titles = [];
    const re = /<h2[^>]*>([^<]+)<\/h2>/g;
    let m;
    while ((m = re.exec(html)) !== null) {
        titles.push({ 
            title: m[1].trim(),
            type: 'movie',           // 'movie' | 'tv' | omit
            year: 2024,              // optional, helps TMDB matching
            section: 'Top Movies'    // optional shelf name
        });
    }
    
    // Or simply return string array:
    // return sb.catalog(['Title 1', 'Title 2', 'Title 3']);
    
    // Or mixed:
    return sb.catalog(titles);
}
```

**Important:** `sb.catalog()` return করে JSON string (`{"version":2,"items":[...]}`), কিন্তু raw array-ও চলে।

#### ধাপ ২: Registry JSON ফাইল hosts করুন

```json
[
  {
    "id": "example_top10",
    "name": "Example Top 10",
    "url": "https://yoursite.com/addons/my_catalog.js",
    "enabled": true
  }
]
```

#### ধাপ ৩: Remote Config-এ registry URL সেট করুন

Firebase Console → Remote Config → `catalog_registry_url` = `https://yoursite.com/addons/registry.json`

**এটাই সব!** কোনো app update লাগবে না — পরেরবার Movies স্ক্রিন খুললে নতুন shelf দেখা যাবে।

## `sb.catalog()` API Reference

```javascript
sb.catalog(items) → string (JSON)
```

**Parameters:**

- `items` — array of:
  - `string` — শুধু title
  - `object` with properties:
    - `title` (string, **required**) — the movie/show name
    - `originalTitle` (string, optional) — original/native title if different
    - `year` (number, optional) — release year, helps disambiguation
    - `type` (string, optional) — `"movie"|"tv"|"series"|"show"|"film"` (normalized internally)
    - `section` (string, optional) — shelf name (e.g. "New Releases", "Trending")
    - `rail` (string, alias for `section`)
    - `posterUrl` (string, optional) — ignored (TMDB poster is always used after match)
    - `mediaType` (alias for `type`)
    - `releaseYear` / `release_year` (aliases for `year`)
    - `name` / `displayName` (aliases for `title`)

**Output:** JSON string `{"version":2,"items":[{"title":"...","year":2024,...}]}`

## TMDB Matching Algorithm

প্রতিটি title এর জন্য:

1. `search/multi` API call (same as user search)
2. প্রতিটি result-কে score করা হয়:
   - **Exact title match:** +100
   - **Prefix match:** +70
   - **Contains match:** +55
   - **Token overlap:** +40-60
   - **Type match (movie/tv):** +25, mismatch: -40
   - **Year exact:** +20, ±1 year: +15, ±2 years: +8, otherwise: -25
3. **Score ≥ 75** + **poster exists** → ম্যান করা
4. ম্যাচ হওয়া `TmdbMedia` object cache করা হয় (30 দিন)
5. ম্যাচ না হলে negative cache (7 দিন, যাতে বারবার search না হয়)

**Result:** provider site-এর title-এর সবচেয়ে কাছের TMDB entry। ভুল ম্যাচের সম্ভাবনা কম, কারণ threshold কঠিন।

## Caching Strategy

| Layer | Cache | TTL |
|---|---|---|
| Netflix HTML | SharedPreferences | 6 ঘণ্টা |
| Merged raw items snapshot | SharedPreferences | 6 ঘণ্টা |
| TMDB matches | SharedPreferences (per title) | 30 দিন |
| Negative matches (not found) | SharedPreferences (per title) | 7 দিন |

**ফলাফল:** একবার load হলে পরেরবার instantly দেখায় (no network), নতুন provider content ৬ ঘণ্টার মধ্যে আসে।

## Limitations & Edge Cases

1. **Max 25 titles per shelf** — TMDB API budget রক্ষা করতে
2. **Max 60 searches per load** — একবারে বেশি title হলে বাকিগুলো পরের load-এ আসবে
3. **No duplicates** — একই TMDB id এক shelf-এ বার বার আসবে না
4. **Poster mandatory** — TMDB-তে poster না থাকলে item বাদ যাবে (দেখানোর মতো কিছু নেই)
5. **Type disambiguation** — একই নামের movie আর TV show থাকলে type/year দিয়ে অलग করা হয়
6. **Concurrent JS addons** — একসাথে সর্বোচ্চ 3টি catalog addon চলবে (QuickJS semaphore)

## Example: Complete Catalog Addon

```javascript
// sonyliv_movies.js
async function generateCatalog(ctx) {
    const base = 'https://www.sonyliv.com';
    const headers = {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36',
        'Accept': 'text/html'
    };
    
    const html = await sb.text(base + '/movies', { headers });
    
    // Simple regex parse (actual site might need different approach)
    const items = [];
    const re = /<div class="titleCard"[^>]*>.*?<h3[^>]*>([^<]+)<\/h3>.*?<span class="year">(\d{4})<\/span>/gs;
    let m;
    while ((m = re.exec(html)) !== null && items.length < 20) {
        items.push({
            title: m[1].trim(),
            year: parseInt(m[2]),
            type: 'movie',
            section: 'SonyLIV Movies'
        });
    }
    
    return sb.catalog(items);
}
```

**Registry entry:**

```json
{
  "id": "sonyliv_movies",
  "name": "SonyLIV Movies",
  "url": "https://youraddons.com/sonyliv_movies.js",
  "enabled": true
}
```

## Troubleshooting

**Q: Shelf দেখা যাচ্ছে না**

- A: Logcat-এ `CatalogManager` filter করুন। HTTP error থাকলে provider URL check করুন।

**Q: "TMDB matched: 0/10"**

- A: Title গুলো TMDB-তে নাই, অথবা সবগুলোতে poster missing। Provider site-এর title spelling check করুন।

**Q: ভুল movie দেখাচ্ছে**

- A: Provider title ambiguous (একই নামের অনেকোগো আছে)। `year` বা `type` field যোগ করলে ম্যাচিং নিখুঁত হবে।

**Q: addon slow / timeout**

- A: ৬০ সেকেন্ড timeout আছে। Addon-এর fetch logic check করুন, concurrency limit (3) respect করছে কিনা দেখুন।

## Future Enhancements (not yet implemented)

- **User-selectable providers** — settings-এ checkbox দিয়ে on/off
- **Refresh button** — manually cache clear করে নতুন data আনা
- **More built-in connectors** — popular providers (Prime Video, Disney+ Hotstar) যোগ করা যেতে পারে যদি public data source থাকে
- **Fallback poster** — TMDB poster না থাকলে provider-এর own poster URL ব্যবহার করা (privacy/ToS considerations)

## Legal Note

শুধু **title metadata** সংগ্রহ করা হয় (public information), কোনো copyrighted content বা DRM-protected stream না। Provider site-এর ToS check করে নিন — কিছু site scraping নিষেধ করে। TMDB official API ব্যবহার হচ্ছে, তাতে কোনো সমস্যা নেই।