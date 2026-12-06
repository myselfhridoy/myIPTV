# Categories Refresh এবং VOD Loading — ব্যবহার ও প্রয়োগ

এটি Android প্রকল্পের **source patch**, তৈরি করা APK নয়। এই patch আগের provider-hub, Sync Addons এবং Live/VOD Cloudflare verification পরিবর্তনসহ প্রকল্পের ওপর তৈরি। আগের কোনো patch বাদ থাকলে বা ফাইলগুলোতে অন্য পরিবর্তন থাকলে আগে মিলিয়ে নিন।

## প্রয়োগ

1. আগের provider-hub, Sync Addons ও Cloudflare verification patch প্রয়োগ হয়েছে এমন project-এর backup নিন। নিরাপদ পদ্ধতি: project root থেকে `git apply --check category-vod-refresh.patch` চালান; check পাস করলে `git apply category-vod-refresh.patch` চালান। Check ব্যর্থ হলে জোর করে প্রয়োগ করবেন না—আপনার পরিবর্তনগুলোর সঙ্গে diff মিলিয়ে merge করুন।
2. বিকল্পভাবে ZIP-এর `app/` ও `docs/` একই relative path-এ project root-এ বসাতে পারেন। ZIP-এর Kotlin ফাইলগুলো **সম্পূর্ণ ফাইল হিসেবে overwrite হবে**; একই ফাইলে পরে আপনার করা পরিবর্তন হারাতে পারে। একই snapshot না হলে diff ব্যবহার করে merge করুন।
3. বিদ্যমান GitHub workflow শুধু root-এর `streambd_redesign_files.zip` এবং `patch.zip` স্বয়ংক্রিয়ভাবে খোলে। আগের patch-গুলো প্রয়োগ হয়ে গেলে এই নতুন ZIP-এর একটি **copy** `patch.zip` নামে root-এ upload/commit করতে পারেন। আগে নিশ্চিত করুন, পুরোনো কোনো unapplied ZIP অনিচ্ছায় আবার প্রয়োগ হচ্ছে না। স্থানীয় পূর্ববর্তী `patch.zip` এই deliverable তৈরি করতে overwrite করা হয়নি। Workflow ভিন্ন হলে সেটির নিয়ম অনুসরণ করুন।
4. Android SDK 36 ও JDK 17 দিয়ে `bash ./gradlew assembleDebug` বা আপনার CI build চালান। এখানে কোনো পূর্ণ build বা APK দেওয়া হয়নি। App data রাখতে বিদ্যমান installation-এর একই application ID ও signing certificate-এর APK দিয়ে update করুন; uninstall/Clear Data করবেন না।

## কী বদলেছে

- **Live → Categories-এর Refresh** এখন category তালিকা নতুন করে আনে। তালিকা আগের মতো থাকলে সব channel playlist একসঙ্গে আবার ডাউনলোড করা হয় না। কোনো category খুলে তার Refresh চাপলে ওই category-র channel playlist-ও নতুন করে আনা হয়—আগে cache বা সফল খালি ফল থাকলেও। Pull-to-refresh gesture যোগ করা হয়নি; বোতাম ব্যবহার করুন।
- একই অনুরোধ চলাকালে বারবার চাপলে নতুন duplicate request না দিয়ে চলমান request ভাগ করা হয়। পুরোনো category/channel তালিকা থাকলে refresh ব্যর্থতায় সেটি রাখা হয় ও Retry দেখায়। তালিকার category URL বদলালে পুরোনো URL-এর cache বাতিল হয়। গ্লোবাল সার্চে সর্বোচ্চ তিনটি category একসঙ্গে preload হয়; সার্চ বন্ধ করলে অপেক্ষমাণ কাজ বন্ধ হয়, ইতিমধ্যে ভাগ করা কয়েকটি কাজ শেষ হতে পারে।
- সফল খালি playlist এবং চিহ্নিত network/HTTP/Oxoo/script execution error আলাদা দেখানো হয়। তবে এটি **সব source-এর error detection-এর নিশ্চয়তা নয়**: YouTube extractor, কিছু JS script বা parser নিজেই failure-কে খালি ফল হিসেবে ফেরত দিতে পারে; এমন ক্ষেত্রে অ্যাপ খালি ফলই দেখাবে। খালি অবস্থার Refresh দিয়ে আবার চেষ্টা করা যায়।
- **VOD Movies & Shows**-এর home এবং search loading/error আলাদা। একটি TMDB row দেরি বা ব্যর্থ হলেও অন্য সফল row আগেই দেখায়; ব্যর্থতায় আগের row রাখা হয় এবং Retry থাকে। শুরুতে responsive skeleton, আসল toolbar ও provider hub দেখায়। সার্চ ব্যর্থ হলে আলাদা Retry দেখা যায়।
- Provider catalog-এর নিজস্ব **Retry** আলাদা কাজ: এটি নির্বাচিত provider-এর catalog session আবার চালায়। সেটি Live Categories Refresh বা TMDB home Retry নয়, এবং provider, নেটওয়ার্ক ও cache-এর কারণে সফল হবেই—এমন নিশ্চয়তা নেই। Sync Addons ও Verify site-এর বিদ্যমান ব্যবস্থা এই patch-এর উদ্দেশ্য নয় এবং অপরিবর্তিত রাখা হয়েছে।

## আপনার WebView URL

হ্যাঁ, নিচের গঠনটি একটি M3U **channel entry** হিসেবে parser চিনতে পারে:

```m3u
#EXTM3U
#EXTINF:-1,Willow
https://playsza.ru/live.php?id=willow|tokenUrl=streambd
```

এটি `.m3u` playlist-এর ভেতরে রাখুন; যে category/playlist ব্যবহার করেন, সেখানে ওই M3U যুক্ত করুন। শুধু ওয়েবপেজের এই লাইনকে playlist-এর ঠিকানা হিসেবে দিলে সেটি নিজে M3U playlist হয়ে যায় না। `tokenUrl`-এর অক্ষরের বড়/ছোট হাতের পার্থক্য parser-এর জন্য গুরুত্বপূর্ণ নয়; `streamPlay`-ও WebView token-এর স্বীকৃত alias।

`streambd` পৃষ্ঠাটি একটি **hidden WebView** দিয়ে খুলে playable media URL খোঁজার চেষ্টা করে; এটি পৃষ্ঠাটিকে সরাসরি পূর্ণ WebView player হিসেবে দেখায় না। Provider-এর নিয়ম ও আপনার access অনুমতি সাপেক্ষে ব্যবহার করুন। Verification লাগলে পূর্ববর্তী Cloudflare patch-এর **Verify site** খুলে নিজে যাচাই সম্পন্ন করুন, তারপর **Retry** চাপুন। Cookie/session, cross-origin iframe, provider policy, DRM বা অন্য কারণে তবুও playback ব্যর্থ হতে পারে। এই নির্দিষ্ট সাইটে Android playback পরীক্ষা করা হয়নি; URL-এর সঠিক syntax কাজ নিশ্চিত করে না।

## পরীক্ষা ও সীমা

- প্রকৃত `MainViewModel`-এ fake repository দিয়ে **33টি** category refresh/cache/error/concurrency/search check পাস। একই ViewModel-এর পূর্ববর্তী Sync Addons regression **21টি** check পাস।
- প্রকৃত `TmdbViewModel`-এ fake TMDB/provider দিয়ে **34টি** home, search ও পৃথক provider Retry check পাস।
- প্রকৃত `LiveRepository`, `OxooPortalHandler` এবং `M3UParser`-এ local HTTP server ও fake Android/API দিয়ে **26টি** check পাস, যার মধ্যে উপরের URL-এর parsing আছে।
- পূর্ববর্তী verification regression: web-session policy **72**, Live player ViewModel **16**, TokenParser dispatch **14** check পাস; VOD addon sync store **75** check পাস। এগুলো real Cloudflare challenge বা provider playback নয়।
- পরিবর্তিত নয়টি Kotlin ফাইল Android/Compose dependencies এবং প্রয়োজনীয় stubs দিয়ে targeted compile হয়েছে। এটি পূর্ণ Gradle compile নয়। পূর্বের পূর্ণ build চেষ্টা এই পরিবেশে শেষ হয়নি। **APK build, বাস্তব ফোন/TV UI, D-pad focus, প্রকৃত নেটওয়ার্ক ও playback পরীক্ষা করা হয়নি।**

পরীক্ষার runner: `docs/category-vod/tests/run_vm_tests.sh` এবং `run_repository_test.sh`। JDK 17, Kotlin 1.9.22 ও coroutine core/test 1.7.3 jar দরকার; repository runner-এর জন্য OkHttp 4.12.0, Okio 3.6.0 ও org.json 20231013 jar-ও প্রয়োজন। প্রয়োজনীয় environment variable প্রতিটি runner-এর প্রথমে দেওয়া আছে।

ডিভাইসে যাচাই করুন: (১) Categories এবং একটি category-র Refresh online/offline/empty cache, (২) search বন্ধ করে আবার খুললে preload ও Retry, (৩) VOD home-এর partial/all failure ও search Retry, (৪) সংকীর্ণ ফোন ও TV-তে skeleton/scroll/D-pad focus, (৫) Live এবং VOD দুটিতে Verify site → Retry ও playback। লগ শেয়ার করলে cookie, authorization, signed URL, token বা গোপন query অংশ বাদ দিন।
