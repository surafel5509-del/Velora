# Velora

**Stories that light you up.** A premium, dark-first movie streaming app for
Android — cinematic, elegant, warm and modern. Completely free: no billing,
no subscriptions.

## Brand

- **Colors** — Background `#0B0B12`, Surface `#15151F`, Primary Violet
  `#7C4DFF`, Accent Amber `#FFB547`, Text `#F5F5FA`, Muted `#A0A0B2`,
  Error `#FF5470`
- **Fonts** — Sora (headings), Inter (body), Noto Sans Ethiopic (Amharic)
- **Mark** — a play triangle formed by a beam of light (adaptive icon,
  animated splash, in-app logo)

## Tech stack

Kotlin · Jetpack Compose · Material 3 · MVVM + Clean Architecture ·
multi-module · Hilt · Coroutines/Flow · Navigation Compose ·
Retrofit/OkHttp + kotlinx.serialization · Room · DataStore · Coil ·
Paging 3 · WorkManager · Media3 ExoPlayer · Supabase (Auth, PostgREST,
Storage, Realtime and Edge Functions over plain REST). minSdk 24,
targetSdk 36.

## Project structure

```
app/                  Application module (MainActivity, Hilt, auth gate, shell)
core/
  designsystem/       Material 3 theme, brand, reusable components
  common/             Result type, error codes, dispatchers, extensions
  domain/             Models, repository interfaces
  data/               Repository impls, Supabase catalog source, session store,
                      profile PIN hashing, syncing My List
  network/            Retrofit clients for Supabase Auth / PostgREST / Functions
                      and the TMDB + frameXTV DTOs
  player/             frameXTV WebView player + postMessage bridge,
                      Media3 ExoPlayer HLS, malicious-redirect blocker
feature/              splash (onboarding), auth, profiles, home, search,
                      details, player, mylist, downloads, notifications,
                      settings
supabase/             SQL migration + Edge Functions (tmdb-proxy,
                      framextv-proxy, stream-url, delete-account,
                      notifications)
admin/                Next.js admin panel (service role, server-side only)
web/                  Public account-deletion request page
.github/workflows/    CI: builds the APK and the admin panel on every push
docs/                 Build guide, Supabase setup, player security
```

## Quick start

1. Open the project in Android Studio (Narwhal+) and run the `app`
   configuration — see [docs/BUILD.md](docs/BUILD.md).
2. Velora ships **no demo or sample content**. Until you connect a Supabase
   project the app shows a "connect your backend" screen with the exact steps.
   Follow [docs/SUPABASE-SETUP.md](docs/SUPABASE-SETUP.md).
3. Copy `local.properties.example` to `local.properties` and add your
   Supabase URL + anon key (never commit real keys).

## Build plan

| Phase | Scope | Status |
| --- | --- | --- |
| 1 | Architecture, brand, theme, components | ✅ Done |
| 2 | Home, Search, Details, My List | ✅ Done |
| 3 | Player (frameXTV WebView + postMessage bridge + ExoPlayer HLS, redirect blocker) | ✅ Done |
| 4 | Supabase backend, auth, profiles + parental PIN, My List sync, settings, account deletion | ✅ Done |
| 5 | Downloads, notifications, watch-history sync, Realtime | ✅ Done |
| 6 | Admin panel (Next.js) | ✅ Done |
| CI | GitHub Actions — builds and tests the APK, builds the admin panel | ✅ Passing |
| 7 | Device testing, optimisation, Play Store release | Next |

## Building in CI

Every push and pull request runs two workflows:

- **`.github/workflows/android.yml`** — three jobs. *Build, test and lint* runs
  JDK 17, `./gradlew assembleDebug test lintDebug` and uploads `Velora-debug.apk`
  (the installable build) plus the test and lint reports. *Build release APK*
  proves `assembleRelease` compiles — that artefact is unsigned and is not
  installable. *Launch the app on an emulator* boots an Android 14 emulator,
  installs the APK, launches MainActivity and recreates it, failing if the app
  crashes on startup.
- **`.github/workflows/admin.yml`** — `npm ci`, type-check, `next build`, then
  starts the panel and smoke-tests `/api/health`.

No secrets are needed, and no configuration either. A Supabase backend has been
deployed for this repository — 12 tables with Row Level Security, 5 Storage
buckets and 5 Edge Functions, all prefixed `velora_` so they can share a project
with other applications — and the build already defaults to it, so the APK from
CI connects and works as soon as you install it. See
[docs/SUPABASE-SETUP.md](docs/SUPABASE-SETUP.md) section 0.

To point the app at a project of your own instead, set `SUPABASE_URL` and
`SUPABASE_ANON_KEY` in `local.properties`, or as repository variables under
Settings → Secrets and variables → Actions → Variables.

Both workflows are green. A green **Android** run proves, on a clean GitHub
runner with no pre-existing state: the project configures and syncs, all 18
modules compile, Hilt/KSP code generation succeeds, the unit tests pass, lint
is clean, **the app installs and starts on a real Android 14 emulator without
crashing**, and both a debug APK and a release APK are produced and uploaded.

If the app ever does crash, it now reports on itself: an uncaught exception is
written to the device and shown on the next launch with a copyable stack trace,
instead of the window simply closing.

## Security & legal

- No secret keys in the Android app — the TMDB key and the service-role key
  live only in Supabase Edge Function secrets.
- Strict Row Level Security: users can only touch their own rows; the
  catalog is publicly readable; admin writes go through the service role.
- Signed, expiring video URLs for owned content.
- **Hardened player WebView** with a malicious-redirect blocker: sandboxed
  iframe + CSP, scheme/host allow-lists, ad/tracking domain blocking, pop-up /
  download / permission / TLS refusal and redirect-loop protection — see
  [docs/PLAYER-SECURITY.md](docs/PLAYER-SECURITY.md).
- Only licensed/owned content. Velora bundles no films, posters or demo
  catalogue of any kind — everything you see comes from your own backend.
- In-app account deletion (Auth user + Postgres rows + Storage files) plus a
  public web deletion-request page (`web/delete-account.html`).
- The admin panel uses the Supabase **service-role key on the server only**.
  Its client module starts with `import "server-only"`, so importing it from a
  client component is a build error — see [admin/README.md](admin/README.md).
