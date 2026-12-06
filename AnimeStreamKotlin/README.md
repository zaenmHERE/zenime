# Zenime Android (Kotlin)

Native Android starter for the Zenime app. UI is Jetpack Compose, metadata/search uses Jikan REST API v4, and the project includes a GitHub Actions debug APK build.

## Important status

- Home and Explore load anime metadata from Jikan.
- Search, detail pages, local watchlist, and light/dark mode are implemented.
- Streaming is **not automatically connected yet**. The referenced AniProject repository requires separately hosted Consumet and Aniwatch API services plus backend configuration (and Redis/Firebase settings for its full feature set). This Android client does not guess those server URLs.
- The Player screen currently accepts a direct HTTPS video URL. Configure your own legal streaming backend and connect its episode/source response to Media3 before expecting episode playback.
- AniProject's README explicitly states the project is strictly non-commercial. Review the upstream license and rights for any use of its code, assets, or streaming sources. Do not redistribute copyrighted episodes.

## Build APK with GitHub Actions

1. Create a new GitHub repository and upload this project.
2. Open **Actions** and enable workflows if GitHub asks.
3. Run **Build Zenime APK** using **Run workflow**, or push to `main`.
4. Open the completed workflow run, then download the `Zenime-debug-apk` artifact.
5. Extract the ZIP and install `app-debug.apk` on Android.

## Local build

Requires JDK 17, Android SDK, and Gradle 8.9:

```bash
gradle :app:assembleDebug
```

## Stack

- Kotlin, Jetpack Compose, Material 3
- Jikan REST API v4 via OkHttp
- Coil image loading
- Media3 dependencies included for the next player integration

## Upstream project

https://github.com/ErickLimaS/anime-website

## Branding

The Android application label, package ID (`com.zan.zenime`), launcher icon, and round launcher icon use the Zenime artwork supplied by the user.

## Streaming backend requirement

The upstream AniProject README requires separately hosted Consumet and Aniwatch API services and environment configuration for its own backend. The Android app currently includes the Jikan catalogue/search and a Media3 direct-URL player; it does not silently assume public third-party streaming endpoints. To enable episode browsing and source selection, deploy/configure your own compatible backend and connect its base URL and response schema in the app.


## Jikan API integration

The app now uses `https://api.jikan.moe/v4` for anime catalogue and search:
- `GET /top/anime?limit=25&filter=airing`
- `GET /anime?q={query}&limit=25&sfw=true&order_by=popularity&sort=asc`

Jikan is an unofficial, read-only MyAnimeList data API. It provides anime metadata, images, scores, synopsis, episode counts, and related public data. It does **not** provide direct full-episode video streams or guarantee playable streaming servers. The app's Media3 player still requires a separate, lawful direct HLS/MP4 source or a backend you control.

Jikan documents a rate limit of 3 requests per second and 60 requests per minute. Avoid rapid repeated searches; HTTP 429 means the client should wait before retrying.


## Jikan endpoints wrapped in `JikanApi.kt`

The Android client now has typed Kotlin entry points returning Jikan's raw JSON response for all requested routes:
- `/anime`, `/anime/{id}`, `/anime/{id}/full`
- `/anime/{id}/characters`, `/staff`, `/episodes`, `/episodes/{episode}`
- `/anime/{id}/news`, `/forum`, `/videos`, `/videos/episodes`, `/pictures`
- `/anime/{id}/statistics`, `/moreinfo`, `/recommendations`, `/userupdates`, `/reviews`
- `/anime/{id}/relations`, `/themes`, `/external`, `/streaming`

The detail screen currently fetches `/anime/{id}/full` and `/anime/{id}/episodes`. Other endpoint methods are available in `JikanApi` for subsequent UI sections. Every request is throttled to avoid exceeding Jikan's published request limits.

Important: `/anime/{id}/streaming` lists official streaming service links where available. It is not an episode media URL API and does not provide direct HLS/MP4 streams.
