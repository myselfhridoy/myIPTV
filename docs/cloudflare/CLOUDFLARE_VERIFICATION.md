# StreamBD: Site verification — Live TV ও VOD

এই পরিবর্তন `tokenUrl=streambd` ও `tokenUrl=streamPlay`-এর জন্য। এটি Cloudflare challenge স্বয়ংক্রিয়ভাবে bypass করে না: অ্যাপের দৃশ্যমান WebView-এ ব্যবহারকারী নিজে challenge সম্পন্ন করেন, তারপর playback নতুন করে চেষ্টা করেন। এটি **source patch, APK নয়**।

## প্রয়োগ ও build

1. এই ZIP তৈরি হয়েছে কথোপকথনে আগে দেওয়া provider-hub ও VOD Sync Addons পরিবর্তনসহ একই project snapshot-এর ওপর। ZIP-এর `app/` ও `docs/` project root-এ একই relative path-এ বসান। ZIP-এ থাকা Kotlin ফাইলগুলো **পূর্ণ ফাইল হিসেবে overwrite** হয়: আপনার project-এ ওই ফাইলগুলোর পরে করা অন্য পরিবর্তন থাকলে আগে backup নিয়ে `cloudflare-verification.patch` দেখে merge করুন। আগের addon, settings ও অন্য ফাইল এই ZIP-এ মুছে দেওয়া হয়নি।
2. এই project-এর বর্তমান GitHub workflow কেবল root-এর `patch.zip` বা `streambd_redesign_files.zip` নিজে খুলে প্রয়োগ করে। পূর্ববর্তী patch প্রয়োগ হয়ে গেলে `cloudflare-verification-patch.zip`-এর একটি copy-এর নাম `patch.zip` করে root-এ upload/commit করতে পারেন। Workflow ভিন্ন হলে তার নিজস্ব নিয়ম অনুসরণ করুন। ZIP-এ workflow ফাইল নেই।
3. Android SDK 36 ও JDK 17 দিয়ে build করুন, উদাহরণ: `bash ./gradlew assembleDebug`। CI সফল হলে বিদ্যমান workflow debug artifact/Release প্রকাশ করে; signed release কেবল প্রয়োজনীয় signing secrets ও build সফল থাকলে পাওয়া যায়। এখানে তৈরি কোনো APK দেওয়া হয়নি।
4. App data রাখতে আগের ইনস্টল করা অ্যাপের **একই application ID এবং একই signing certificate**-এর APK দিয়ে update install করুন। আলাদা key-এর APK update হিসেবে install হবে না। Uninstall করলে সাধারণত app data মুছে যায়—data রাখতে uninstall বা Clear Data করবেন না। Debug ও release key সাধারণত এক নয়।

## কীভাবে ব্যবহার করবেন

1. `streambd`/`streamPlay` token-যুক্ত Live channel বা VOD source খুলুন। Playback error হলে **Verify site** পাওয়া যাবে; loading চললে প্রায় পাঁচ সেকেন্ড পর বোতামটি দেখাবে। অন্য token type-এ বোতামটি দেখানো হয় না।
2. **Verify site** চাপুন। আগের foreground resolve বন্ধ হয়ে অ্যাপের নিজের WebView-এ source page খুলবে। সেখানে site-এর চাওয়া verification নিজে সম্পন্ন করুন; কোনো challenge না থাকলে page load হতে দিন।
3. এরপর dialog-এর **Retry** চাপুন। অ্যাপ নতুন করে resolve ও playback চেষ্টা করবে। **Cancel** করলে playback paused অবস্থায় থাকবে; চাইলে আবার Verify site বা Retry চাপতে পারবেন।
4. TV-তে D-pad দিয়ে পেজে যেতে **Focus page** ব্যবহার করুন। কিছু challenge বা site-এর নিজস্ব controls remote দিয়ে কাজ নাও করতে পারে; প্রয়োজনে USB/Bluetooth mouse ব্যবহার করুন। ফোনে touch ব্যবহার করুন।

উদাহরণ—প্রকৃত credential নয়:

```text
Live URL: https://example.test/watch|tokenurl=streambd
VOD addon source: {"url":"https://example.test/watch","provider":"Example","tokenUrl":"streamPlay"}
```

VOD source-এ token URL-এর `|tokenurl=...` অংশ হিসেবেও দেওয়া যায়; inline token ও headers থাকলে সংশ্লিষ্ট addon field-এর আগে সেগুলো বিবেচিত হয়। Live-এও source URL-এর token channel-এর token-এর আগে বিবেচিত হয়। **Verify site**-এর URL অবশ্যই HTTP(S), valid host ও userinfo-বিহীন হতে হবে।

## Session ও নিরাপত্তার সীমা

- Verify dialog ও hidden resolver একই app WebView storage ব্যবহার করে এবং source-এ explicit User-Agent না থাকলে একই device WebView-এর default UA ব্যবহার করে। Browser-এর Chrome storage আলাদা; Chrome-এ solve করলেই app WebView-এ একই session আছে ধরে নেওয়া যায় না। Retry-তে cookie flush best-effort; কোনো cookie, `cf_clearance`, page finish বা flush-কে verification success ধরা হয় না। প্রকৃত success হলো protected resource/playback কাজ করা।
- Native playback-এ WebView cookie কেবল sniff-এর **current top-level origin** (scheme + host + port)-এর request URL-এ প্রয়োজন অনুযায়ী নেওয়া হয়। Cross-origin media/redirect-এ page-এর cookie যোগ করা হয় না; অন্য origin-এর iframe/partitioned cookie আন্দাজ করে export করা হয় না। First-party native response cookie-র domain/path/Secure/expiry মানা হয়। নতুন scoped playback factory-তে native cookie store নতুন হয়; verification-এর Retry পুরোনো source সরিয়ে নতুন factory তৈরি করার চেষ্টা করে, যাতে পুরোনো value প্রাধান্য না পায়।
- Scoped native playback-এ media origin বদলালে authorization ও arbitrary custom headers সরানো হয়; Referer/Origin থাকলে কেবল origin অংশ যেতে পারে। HTTPS থেকে অনিরাপদ HTTP media downgrade বা URL-এর userinfo scoped playback-এ আটকানো হয়। Scoped native media ও provider shortcut normal certificate validation ব্যবহার করে; TLS error উপেক্ষা করা হয় না।
- নিরাপত্তার জন্য playlist/addon-এর raw `Cookie` বা `Authorization` verification/hidden page-এ inject করা হয় না; raw Cookie native playback-এ blindly copy করা হয় না। Source-এ দেওয়া Referer/Origin navigation header হিসেবে পাঠানো হতে পারে, তাই সেখানেও গোপন তথ্য না রাখাই ভালো। WebView-তে আলাদা login প্রয়োজন হলে ব্যবহারকারীকে নিজে করতে হবে।
- Scoped DRM-এর আলাদা license callback-এ media cookie, authorization বা arbitrary custom headers কপি হয় না; Referer/Origin থেকে কেবল origin অংশ রাখা হয়। যে license server বা CDN বিশেষ credential, পূর্ণ-path Referer বা আলাদা origin-এর cookie চায়, তার playback এই নিরাপদ সীমার কারণে ব্যর্থ হতে পারে। Official provider integration বা আলাদা অনুমোদিত credential ব্যবস্থা প্রয়োজন হতে পারে।
- Cloudflare/device binding, WebView বনাম native client fingerprint, IP বা UA পরিবর্তন, cookie expiry, site policy, region, network ও codec-এর কারণে verification-এর পরেও 403 বা playback error হতে পারে। ভিন্ন domain-এর embedded challenge আর top-level page-এর clearance এক নাও হতে পারে। বিশেষ করে বিদ্যমান Sportsupa shortcut আলাদা embed origin sniff করতে পারে; মূল page verify করলেই সেই embed verify হয়েছে—এমন নিশ্চয়তা নেই। এই patch সব provider-এ কাজ করবে বলে দাবি করা হচ্ছে না।

## পরীক্ষা ও সমস্যা জানানো

- Session policy: **72টি JVM check পাস**, বাস্তব OkHttp ও local HTTP server দিয়ে; origin/port, redirect, cookie path/Secure/delete, stale-cookie shadowing, header stripping ও Live/VOD target পরীক্ষা। `docs/cloudflare/tests/run_web_session_test.sh`-এ প্রয়োজনীয় jar ও Kotlin সেট করে চালানো যায়। এটি বাস্তব Android CookieManager বা Cloudflare পরীক্ষা নয়।
- প্রকৃত `LivePlayerViewModel`-এ **16টি check পাস**, fake resolver/Android stub ব্যবহার করে: verification pause, cancellation, retry, stale result, web-token cache/prefetch skip ও cached fast-path race। `docs/cloudflare/tests/run_live_vm_test.sh` দেখুন।
- প্রকৃত `TokenParser`-এর **14টি dispatch check পাস**, fake WebView ও Android stub দিয়ে: token precedence, invalid URL, UA ও provider host matching। এটি live provider test নয়; `docs/cloudflare/tests/run_token_dispatch_test.sh` দেখুন।
- Android SDK 36, প্রকৃত Media3/Compose dependencies ও Compose compiler দিয়ে resolver/sniffer/core, dialog, player controls, Live/VOD screen ও ViewModel-এর targeted compile পাস; কিছু অন্য project class stub করা হয়েছে। উভয় embedded JS hook-এর syntax-ও পরীক্ষা হয়েছে। এটি পূর্ণ Android build-এর বিকল্প নয়।
- **পূর্ণ Gradle build বা APK তৈরি হয়নি**: স্থানীয় `assembleDebug`-এর daemon বন্ধ হয়ে যায়, এবং পরে Kotlin compile এই পরিবেশে শেষ হয়নি। **ফোন/TV, বাস্তব Cloudflare challenge ও playback পরীক্ষা করা হয়নি।** CI/build ও device পরীক্ষা জরুরি।

Device test-এ Live ও VOD আলাদাভাবে verify → retry → ভিডিও চলা/seek, cancel → retry, channel/source switch ও TV focus পরীক্ষা করুন। সমস্যা থাকলে Android version, Android System WebView version, phone/TV model, কোন ধাপে কী error এবং শুধুমাত্র domain বা credentials/query ছাড়া sample URL জানাতে পারেন। **Cookie, clearance, authorization, signed URL বা token value পাঠাবেন না।**
