# StreamPlay product chart

## Product
StreamPlay is an Android streaming app for watching live TV and discovering/playing movies and series from the user's configured providers.

## Platforms
- Android phones and tablets.
- Android TV / Google TV with D-pad and remote navigation.
- Treat phone and TV as separate interaction layouts, not scaled versions of one layout.

## Top tasks
1. Find a movie or series and understand its details before playback.
2. Select a season and episode, then find and play a working stream.
3. Browse live TV providers and channels and start playback.

## Brand decisions
- Product name: StreamPlay.
- Existing dark cinematic identity and red accent are intentional brand choices; retain them.
- Aim for a distinctive, content-led streaming interface, not generic dashboard cards or decorative marketing copy.
- Use real TMDB metadata and real provider/source data only. Never invent ratings, availability, counts, cast, episode details, or stream quality.

## Platform and accessibility constraints
- Respect Android status bar, display cutout, navigation bar, gesture area, and IME insets.
- Keep Material 3 semantics, readable text scaling, accessible labels, and visible focus.
- TV D-pad focus and restoration are critical: preserve focus across screen transitions, dialogs, drawer close/reopen, and content updates.
- Keep existing navigation, routes, playback, source resolution, playlist parsing, APIs, and analytics unless explicitly approved.

## Off limits
- Do not remove or redefine frequently used controls or gestures.
- Do not change business logic or data flow as a side effect of visual work.
- Do not claim runtime, screenshot, accessibility, or performance checks passed unless actually run.
- Do not treat a successful build as proof of good UI.
- Do not add IMDb data through unofficial scraping or imply IMDb API access. TMDB is the metadata source unless a legitimate integration is added.
