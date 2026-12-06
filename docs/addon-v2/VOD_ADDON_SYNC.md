# Settings → Sync Addons (VOD)

নতুন VOD addon registry-তে যোগ করলে বা একই URL-এ কোনো addon-এর JS বদলালে **Clear Data ছাড়া** সেটি নেওয়ার জন্য এই patch। এটি আগের SDK-v2/provider patch থাকা একই StreamBD project-এর ওপর প্রযোজ্য; `AddonV2Runtime.kt` ও `addon_sdk_v2.js` সেই আগের build-এ থাকতে হবে। এটি APK নয়—সোর্স পরিবর্তন করে build ও install করতে হবে।

## ব্যবহার

1. আগের SDK-v2/provider patch যদি এখনো project-এ প্রয়োগ না হয়ে থাকে, আগে সেটি প্রয়োগ করুন। তারপর এই sync patch-এর ফাইলগুলো project root-এ একই relative path-এ বসান। ভিন্ন সংস্করণের project হলে পুরো ফাইল overwrite করার আগে পার্থক্য merge করুন।
2. অ্যাপ build করুন এবং **আগের ইনস্টল করা অ্যাপের একই application ID ও signing certificate** দিয়ে update install করুন। আলাদা signing key হলে Android update প্রত্যাখ্যান করতে পারে; uninstall করলে সাধারণত app data মুছে যায়, তাই data রাখতে uninstall করবেন না।
3. Addon-এর raw JS এমন একটি URL-এ host করুন যা অ্যাপের ডিভাইস থেকে পাওয়া যায়। বিদ্যমান **VOD addon registry JSON array**-এ তার `id`, `name`, `url` ও `"enabled": true` রাখুন। এই patch নিজে JS host বা registry প্রকাশ করে না।
4. নতুন build-এ **Settings → Sync Addons** চাপুন। Sync চলাকালীন spinner দেখাবে। সফল হলে মোট addon ও enabled-এর সংখ্যা দেখাবে; ব্যর্থ হলে কারণ ও retry message দেখাবে।
5. Movie বা series-এর source আবার খুলুন/Refresh করুন। সফল sync-এর পর আগের VOD result ও script cache invalidated হয়; source খোঁজার সময় প্রয়োজনীয় enabled addon-এর JS নতুন করে download হয়। আগের অ্যাপ settings, playlist, addon-এর `sb.storage` এবং অন্য app data মুছে ফেলা হয় না।

### GitHub Actions-এর patch upload

এই project-এর বর্তমান `.github/workflows/build.yml` শুধু repo root-এর `patch.zip` বা `streambd_redesign_files.zip` স্বয়ংক্রিয়ভাবে খুলে প্রয়োগ করে। আগে থেকে চলমান/পুরোনো `patch.zip` প্রয়োজনমতো প্রয়োগ হয়ে গেলে, নতুন `addon-sync-patch.zip`-এর **একটি copy**-র নাম `patch.zip` করে root-এ upload/commit করতে পারেন। আগের আলাদা patch archive বদলানোর প্রয়োজন নেই। আপনার workflow আলাদা হলে তার নিয়ম অনুসরণ করুন। CI থেকে আসা APK-ও আগের app-এর একই signing key দিয়ে signed না হলে data রেখে update হবে না।

## Sync ঠিক কী করে

- বর্তমানে সক্রিয় Remote Config-এর **VOD addon registry URL** থেকে `Cache-Control: no-cache` দিয়ে registry নেয়, HTTP status ও JSON যাচাই করে এবং পুরোনো তালিকার সঙ্গে merge করে। URL নিজে Firebase-এ বদলে থাকলে আগে অ্যাপকে নতুন Remote Config activate করতে হবে; এই বাটন নিজে Firebase Remote Config fetch করায় না।
- একই `id` থাকলে registry-র `name`, `url` ও `enabled` update হয়। নতুন `id` যোগ হয়। আগের আচরণের সঙ্গে সামঞ্জস্য রাখতে registry থেকে অনুপস্থিত পুরোনো saved entry **মোছা হয় না**। কোনো পুরোনো entry বন্ধ করতে registry-তে সেই `id` রেখে `"enabled": false` দিন। `enabled` না থাকলে নতুন parser-এর default `true`।
- Registry সঠিকভাবে fetch, parse ও save হলেই script cache-এর generation বদলায়। Sync শুরু হওয়ার আগে চলা পুরোনো script download পরে শেষ হলেও সেটি নতুন cache দূষিত করতে পারে না; পুরোনো source callback-ও উপেক্ষা করা হয়।
- Registry নেটওয়ার্ক/HTTP/JSON সমস্যায় sync ব্যর্থ হলে আগের registry, script cache ও source results রাখা হয়। Save failure-ও failure হিসেবে দেখানো হয়। Sync success কেবল registry সফলভাবে নেওয়া ও cache invalidation বোঝায়—**প্রতিটি script URL, addon source বা playback সফল হবে তার নিশ্চয়তা নয়**। Script-গুলো পরবর্তী VOD source lookup-এ download করা হয়।
- Request-এ cache revalidation চাওয়া হয়, URL-এর query বদলানো হয় না। আপনার CDN/host যদি পুরোনো JS বা JSON cache করে রাখে, তার cache purge বা expiry পর্যন্ত অপেক্ষা লাগতে পারে।
- এটি **VOD source addon**-এর sync; আলাদা catalog addon registry, live playlist cache বা Firebase Remote Config নিজে refresh করে না। বিদ্যমান নিরাপদ DNS সীমাবদ্ধতাও বদলায় না।

## সমস্যা হলে

- Error দেখালে internet, সক্রিয় registry URL, HTTP status, JSON array, প্রতিটি entry-র `id/name/url`, একাধিক একই `id` এবং `enabled` boolean যাচাই করে আবার Sync চাপুন।
- Success হলেও source না এলে সংশ্লিষ্ট JS URL-এ raw JavaScript পাওয়া যায় কি না ও addon-এর নিজস্ব network/provider কাজ করছে কি না পরীক্ষা করুন। Registry success-এর সময় JS download বা playback যাচাই হয় না।
- Saved addon list আগে থেকেই malformed হলে নিরাপদে merge করা যায় না; sync error দেখাবে এবং সেই তালিকা overwrite করবে না। আগে ব্যাকআপ নিয়ে list ঠিক করুন; অন্যান্য app data মুছে ফেলার প্রয়োজন অনুমান করবেন না।

## যাচাই

- Production VOD registry/cache ও HTTP adapter-এর **৭৫টি JVM check** পাস: নতুন entry, URL/name/enabled পরিবর্তন, network/HTTP/JSON/save failure, cache invalidation, cancellation এবং late-download race সহ। Android annotations stubbed; network পরীক্ষায় বাস্তব OkHttp-এর in-process interceptor ব্যবহার করা হয়েছে। `tests/run_vod_addon_sync.sh` দিয়ে স্থানীয় Kotlin ও নির্দিষ্ট dependency jar নিয়ে আবার চালানো যায়।
- Actual `QuickJsAddonManager` ও JVM QuickJS ব্যবহার করে **১৪টি integration check** পাস; Android API stubbed। Actual `MainViewModel`-এর state/reset/race বিষয়ে **২১টি check** পাস; services stubbed। পরিবর্তিত Kotlin/Compose ফাইলগুলো একসঙ্গে Compose compiler 1.5.8 দিয়ে compile হয়েছে, কিছু app service stubbed।
- **পূর্ণ Android Gradle build, নতুন APK install, touch/TV remote-এ UI এবং বাস্তব playback device-এ পরীক্ষা করা হয়নি।** একই signing key দিয়ে update install ও ফোন/TV-তে বাস্তব পরীক্ষা করতে হবে।
