# Velora — build & test guide

## Prerequisites

- **Android Studio** Narwhal (2025.1) or newer — recommended, because the
  project uses AGP 8.13. If your Studio is older, see
  [Troubleshooting](#troubleshooting) for the AGP downgrade path.
- **JDK 17** — bundled with Android Studio (Settings → Build Tools → Gradle →
  Gradle JDK). No separate Java install needed.
- An **emulator (API 24+)** or a physical device with USB debugging.
- Internet on first sync (Gradle 8.13 and dependencies are downloaded once).

**You do not need a Supabase project to build or run the app.** Velora ships
no demo content, so without a backend the app runs and shows an honest
"connect your backend" screen with the setup steps. To sign in, see the
catalogue and sync My List, follow
[docs/SUPABASE-SETUP.md](SUPABASE-SETUP.md) and add `SUPABASE_URL` /
`SUPABASE_ANON_KEY` to `local.properties` (never in chat, never committed).

## Build & run

1. Open the `Velora` folder in Android Studio.
2. Let Gradle sync finish (first sync downloads the Gradle distribution and
   all dependencies — this can take a few minutes).
3. Select the `app` run configuration and press **Run** (▶) on your
   emulator/device.

Run the unit tests with:

```bash
./gradlew test              # everything
./gradlew :core:player:test # redirect blocker, embed URLs, postMessage bridge
./gradlew :core:data:test   # PIN hashing, Supabase error codes, My List mapping
./gradlew :feature:auth:test # form and phone/OTP validation
```

They cover formatting/result helpers, the Search and My List UI-state rules,
the player's redirect blocker and postMessage parsing, parental PIN hashing,
Supabase error mapping and the auth form rules — no emulator needed.

## What you should see (Phase 4 — account, profiles, settings)

### First launch

1. System splash → animated beam-of-light logo with "Stories that light you up".
2. **Onboarding** — three swipeable pages (Skip / Next / Get started). Shown
   once; the flag is stored on the device in DataStore.
3. **Then one of three things:**
   - *No Supabase keys in `local.properties`* → the in-app **setup guide**: the
     four steps to connect a project. Nothing is faked.
   - *Backend configured, nobody signed in* → the welcome screen.
   - *Backend configured and signed in* → "Who's watching?" then the app.

### Welcome & sign-in

| Path | What to check |
| --- | --- |
| Sign up | Name + email + password. With *Confirm email* on in Supabase, the app says "check your email"; with it off, you land straight in the app. |
| Sign in | Wrong password → the readable Supabase message ("Invalid login credentials"), not a crash. |
| Phone | Enter `09…` or `+251…` — it is normalised to `+251…`. A 6-digit code arrives by SMS; "Resend in 30s" counts down. |
| Google | Opens the system browser on Supabase's authorise page and returns through `velora://login-callback`. The tokens are verified against the backend before a session is created. |
| Forgot password | Sends the reset email and shows the "check your email" state. |

### Profiles ("Who's watching?")

- The account's profiles load from the `profiles` table; the owner profile is
  created automatically on sign-up.
- **Add profile** → name + a *Kids profile* switch. Maximum 5.
- **Manage** → rename, set a 4-digit **parental PIN**, remove (the main profile
  cannot be removed).
- A profile with a PIN shows a lock badge; selecting it asks for the PIN, and
  three wrong attempts show a hint. The PIN is stored as a salted SHA-256 hash,
  never in plain text — not on the device, not in Postgres.

### Settings

- **Account** — who is signed in, quick profile switching, *Manage profiles*.
- **Playback** — streaming quality (Auto/1080p/720p/480p/360p), data saver,
  autoplay next episode, subtitles on by default.
- **Downloads** — Wi-Fi-only toggle (Phase 5 wires the download engine).
- **Appearance & language** — dark/light theme and English / አማርኛ.
- **Privacy** — the privacy policy link and a plain-language summary of what
  Velora stores.
- **Account actions** — sign out, sign out of all devices, **delete account**.

### Account deletion (mandatory, and complete)

**Settings → Delete account** is a two-step flow:

1. A dialog listing exactly what will be erased: the Auth user, the profiles
   and PINs, My List / watch history / watch progress, the settings and any
   uploaded files.
2. A second dialog that will not enable the button until you type `DELETE`.

Confirming calls the `delete-account` Edge Function with your JWT; the
function runs with the service-role key and deletes Storage files, every row in
`profiles`, `my_list`, `watch_history`, `watch_progress`,
`user_preferences` and `notifications`, and finally the Auth user. Local
session, preferences and My List are wiped too. There is also a public web
form (`web/delete-account.html`) for requests from a browser.

## What you should see (Phase 3 — player)

Press **Play** on the hero banner or on any Details screen.

| Area | What to check |
| --- | --- |
| Loading | "Securing the stream…" spinner while the source is prepared |
| Video | The frameXTV embed plays inside a sandboxed iframe — only point it at content you own or are licensed to stream |
| Controls | Tap once to show/hide; they auto-hide after 3.5s while playing |
| Double tap | Right side seeks +10s, left side seeks −10s |
| Swipes | Drag up/down on the left half for brightness, right half for volume |
| Seek bar | Amber slider with elapsed / total time |
| Speed | 0.5x – 2x picker |
| Provider | Auto / Vega / Nebula / Sirius / Solis (rebuilds the embed) |
| Subtitles | Off / English / አማርኛ (Amharic) |
| Skip intro | Appears on episodes during the first 85 seconds |
| Next episode | Appears on series and switches episodes |
| Resume | Leave mid-film and come back — it resumes where you stopped |
| Screen | Stays awake, system bars hidden, rotation does not restart playback |
| **Shield** | Top-right badge reads "Protected"; it turns into "N blocked" (violet) the moment the embed tries a pop-up, redirect, forced download or `intent://` jump. Tap it for the full list. |
| **Embed controls** | By default Velora's own controls own the screen (safer — you cannot tap a fake play button inside an ad). If a provider needs a tap on its own play button, use the **Embed controls** chip, then **Use Velora controls** to come back. Blocking stays active either way. |

If a stream fails, the error screen offers **Try again**, **Try another
provider** and **Try another mirror** (framextv.app → .cc → .xyz).

To exercise the **Media3 ExoPlayer** path instead of the embed, give a title a
direct stream you own or are licensed to serve — the URL comes from the
`stream-url` Edge Function, which signs and expires it, so no long-lived link
ever ships in the app. The player then uses ExoPlayer with adaptive HLS, and
the quality and audio track pickers appear (they read the tracks the stream
actually offers).

### Malicious redirect blocker

The WebView player blocks malicious redirects by design — pop-ups, forced
downloads, `intent://` and `market://` links, bare-IP hosts, redirect loops, ad
networks, third-party cookies and insecure connections. The full behaviour and
how to extend the block list are documented in
[docs/PLAYER-SECURITY.md](PLAYER-SECURITY.md), and the rules are covered by
unit tests:

```bash
./gradlew :core:player:test
```

## What you should see (Phase 2 — browse)

With a backend connected and a TMDB key set, the tabs show real catalogue data.
Before that, Home, Search and Details each show the "connect your backend"
state instead of invented titles.

### Home

| Area | What to check |
| --- | --- |
| Hero carousel | Trending titles, auto-advancing every 5s, amber page indicators |
| Continue Watching | Titles you have started, with an amber progress bar (stored locally) |
| Trending Now | Ranked by popularity, horizontal poster row |
| Top 10 in Your Country | Oversized gradient numerals 1–10 behind the posters |
| Genre rows | One row per genre that actually returns titles |
| Recommended For You | Similar titles based on the top trending item |

Posters come from TMDB image URLs, cached by Coil. Loading shows shimmer
skeletons; an empty or failed load shows a real empty/error state with **Try
again**; no backend shows the setup notice.

### Search

- Type a query — results update as you type (300ms debounce); the keyboard
  search key commits the query and stores it in **Recent searches**.
- **Mic button** → asks for the microphone permission, then opens the system
  speech recognizer (use a device/emulator with Google app installed). If the
  permission is denied, an inline message explains why.
- **Filters** → genre, rating, decade and language chips; several can be
  combined and **Clear all** resets them.
- Idle state shows recent searches (clearable) and a "Browse genres" row;
  no-match queries show a "No results" state.

### Details

Tap any poster (the tapped card morphs into the details artwork with a shared
element transition):

- Backdrop header with back + share buttons, title, rating / year / runtime or
  season count / HD / language, and genre badges.
- **Play / Resume**, **My List** (toggles, with a snackbar confirmation) and
  **Share** (Android share sheet).
- **Story** synopsis with Read more / Show less.
- **Cast** row (initials on a brand gradient when there is no photo).
- For series a season selector and the episode list with runtime.
- **More Like This** row and an **About this title** glass panel.

### My List

- Grid of saved titles with **All / Movies / Series** filters and a count.
- Press and hold a poster → confirmation dialog → removal, with an **Undo**
  snackbar. **Clear all** asks for confirmation first.
- Empty state explains how to save titles and offers a "Find something to
  watch" button back to Home.
- The list is stored on the device (works offline, survives restarts) and, once
  you are signed in, synced to the Supabase `my_list` table — add something on
  one device and it appears on another.

## What you should see (Phase 5 — downloads, notifications, sync)

### Downloads

- The **Downloads** tab is now a real download manager: a storage card showing
  what Velora uses and what is free on the device, a quality / Wi-Fi-only card,
  and the queue itself.
- Downloads live in the app's own folder
  `Android/data/com.velora.app/files/Movies/Velora/`, so they are removed on
  uninstall and are invisible to other apps. No storage permission is needed on
  any supported Android version.
- A download streams with OkHttp into `<id>.part` and is renamed only when it
  finishes, so a half-written file is never mistaken for a real one. Pause and
  resume use an HTTP `Range` request and continue from the bytes already on
  disk — a 1 GB file is not thrown away when you pause it.
- Tap **Download** on a title's Details page. Because Velora only downloads
  streams you host or are licensed to distribute, a title without a direct
  `stream_url` explains that instead of failing silently.
- With **Wi-Fi only** on (the default), a download started on mobile data is
  queued as "Waiting for Wi-Fi" and starts by itself as soon as Wi-Fi comes
  back.
- If the list is empty the screen says so plainly — there is no pretend
  progress.

### Notifications

- A **bell** with a live unread count sits in the top corner of Home; tapping it
  opens the Notifications screen.
- Rows come from the Supabase `notifications` table: your own rows plus
  broadcasts (rows whose `user_id` is null). They are cached on the device, so
  the list and the badge work offline.
- Tapping a notification marks it read and opens whatever it points at — a
  title, Home, My List or Downloads. "Mark all read" and per-row dismiss both
  work.

### Watch history and cross-device sync

- My List now has two halves: **Saved** and **History**. History lists what was
  watched, newest first, with the episode and the date.
- Watch history is written to the device as playback advances and mirrored to
  the `velora_watch_history` table, so it follows the account between devices.
- Resume positions are pushed to `watch_progress` on every save and pulled back
  on sign-in, keeping whichever position is newer.
- **Supabase Realtime** keeps both live: one WebSocket per signed-in user,
  sending the Phoenix heartbeat every 25 seconds and listening for
  `postgres_changes` on `watch_progress` and `notifications`. It opens when the
  app comes to the foreground and closes when it leaves. If it cannot connect,
  nothing breaks — every screen still works from its local store.

## What you should see (Phase 6 — admin panel)

See [../admin/README.md](../admin/README.md). In short:

```bash
cd admin && cp .env.example .env.local && npm install && npm run dev
```

then open http://localhost:3100. Sign in with an account listed in
`ADMIN_EMAILS`. The panel manages movies, series and episodes (including
subtitle URLs and skip-intro timings), categories, banners, users, broadcast
notifications and dashboard analytics. It uses the Supabase service-role key on
the server only.

## Building on GitHub Actions

The repository ships two workflows, so the app is built by CI on every push —
you do not need a local Android SDK to get an APK.

1. Push this repository to GitHub.
2. Open the **Actions** tab. The **Android** workflow runs automatically:
   JDK 17 → `./gradlew assembleDebug` → `./gradlew test` → `./gradlew lintDebug`.
3. When it finishes, open the run and download **velora-debug-apk** from the
   Artifacts section. Unzip it and install `Velora-debug.apk`. That is the
   installable build.

   The other artefact, `velora-release-apk-UNSIGNED-not-installable`, is built
   but deliberately **unsigned** — the Play Store signing key must not live in
   CI — so Android will refuse to install it. It exists to prove the release
   variant compiles.
4. Test and lint reports are in the **velora-reports** artifact, and a summary
   of every test suite appears on the run page itself.

The APK is already connected: the build defaults `SUPABASE_URL` and
`SUPABASE_ANON_KEY` to the deployed Velora backend, so there is nothing to
configure. To point it at a project of your own instead, add two repository
**variables** (not secrets) under Settings → Secrets and variables → Actions →
Variables:

| Variable | Value |
| --- | --- |
| `SUPABASE_URL` | `https://<ref>.supabase.co` |
| `SUPABASE_ANON_KEY` | your publishable anon key |

These are the same two values you would put in `local.properties`; the anon key
is publishable by design and Row Level Security is what protects your data. The
service-role key and the TMDB key must never go anywhere near CI variables — the
first belongs in the admin host's secret store, the second in the Supabase Edge
Function secrets.

If the variables are not set, the built-in defaults apply and the app still
connects. If you blank them out deliberately, the build succeeds and the APK
shows the "connect your backend" screens, which is the correct behaviour for an
unconfigured build.

### What a green Android run actually proves

All three jobs — **Build, test and lint**, **Build release APK** and **Launch the
app on an emulator** — pass on GitHub. From a clean checkout on a hosted
runner, with no pre-existing state, that means:

* Gradle 8.13 configures all 18 modules and Kotlin 2.2.20 compiles 155 files.
* KSP/Hilt generates its components.
* The JVM unit tests pass with no failures and `lintDebug` reports no errors.
* The app is **installed on a real Android 14 emulator, launched, left running,
  and recreated** without crashing — the job fails unless at least three
  instrumented launch tests actually executed.
* Both a debug APK and a release APK are produced and uploaded.

That last point is the important one. Compilation alone never proved the app
could start: the first APK built by CI crashed the moment it was opened, and
every check was green.

### If CI goes red

The workflow writes every Gradle invocation to `build-logs/`, and on failure a
**Publish the Gradle log to the branch** step commits them to `ci-logs/`
alongside `errors.txt`, a digest that pulls out the failed tasks, the compiler
and KSP errors, the "What went wrong" section and the failing test names. That
makes a red build diagnosable with `git fetch && git reset --hard` even where
Actions log downloads are unavailable. The step only runs on failure, and
`ci-logs/` is git-ignored and deleted from the branch once the build is green.

### Still to come (by plan)

Phase 7 is device testing, optimisation (baseline profiles, cold-start
measurement on mid-range hardware) and the Play Store release bundle, including
signing configuration.

## Verify the brand assets

- **Launcher icon** — violet→amber play triangle on a deep-space gradient
  (adaptive icon + legacy PNGs for all densities, plus a monochrome variant
  for themed icons).
- **Fonts** — headings render in Sora, body in Inter; Amharic text falls back
  to Noto Sans Ethiopic per glyph.
- **Theme** — Settings → dark/light toggle; status/navigation bar icon colors
  follow the theme.

## Troubleshooting

- **"Unsupported Gradle version" / AGP mismatch** — if your Android Studio is
  older than Narwhal, downgrade in `gradle/libs.versions.toml`
  (`agp = "8.11.1"`) and set
  `distributionUrl=https\\://services.gradle.org/distributions/gradle-8.11.1-bin.zip`
  in `gradle/wrapper/gradle-wrapper.properties`, then re-sync.
- **SDK location not found** — open SDK Manager once in Android Studio so
  `local.properties` gets a valid `sdk.dir` (don't overwrite the Supabase keys
  if you added them — keep both in the same file).
- **Every screen says "Connect your backend"** — `SUPABASE_URL` /
  `SUPABASE_ANON_KEY` are missing or still contain `placeholder`. Fill them in,
  sync Gradle and rebuild; the values are baked in at build time.
- **Sign-up says "check your email" but no mail arrives** — Supabase's built-in
  SMTP is rate-limited. Configure custom SMTP, or turn off *Confirm email* in
  Authentication → Providers → Email while developing.
- **Google sign-in returns to the browser instead of the app** — add
  `velora://login-callback` under Authentication → URL Configuration →
  Redirect URLs. The intent filter is already in the manifest.
- **Phone code never arrives** — configure an SMS provider under Authentication
  → Providers → Phone; Supabase's test OTPs work only for numbers you register.
- **Home is empty although the backend is connected** — set the `TMDB_API_KEY`
  secret on the `tmdb-proxy` function, then retry. Velora shows real data or an
  honest empty state, never sample films.
- **Voice search does nothing on the emulator** — the system recognizer needs
  the Google app; test on a physical device, or check the permission in
  Settings → Apps → Velora → Permissions → Microphone.
- **Red squiggles on `R.font.*`** — make sure the `core:designsystem` module
  finished syncing; the font files live in
  `core/designsystem/src/main/res/font/`.
- **Player shows "Playback stopped" immediately** — the embed may be offline or
  blocked on your network; use *Try another mirror*. If frameXTV is unreachable
  entirely, give the title a direct stream from the `stream-url` function to
  verify the ExoPlayer path.
- **The embed refuses to play sandboxed** — set `sandboxedEmbed = false` in
  `PlayerScreen`'s `VeloraFrameXtvWebView` call for debugging only; the
  redirect blocker still applies.
- **A download sits on "Waiting for Wi-Fi"** — that is the Wi-Fi-only rule
  doing its job. Turn it off in the Downloads tab, or connect to Wi-Fi and it
  starts on its own.
- **The Download button says the title cannot be downloaded** — Velora only
  downloads streams you host or are licensed to distribute. Give the title a
  `stream_url` in the admin panel (or through the `stream-url` Edge Function) and
  the button starts working.
- **The notification badge never appears** — the rows live in the Supabase
  `velora_notifications` table. Send one from the admin panel's Notifications screen,
  or insert a row in `velora_notifications` with a null `user_id` to broadcast.
- **Watch history does not follow to a second device** — both devices must be
  signed in to the same account and the `velora_watch_history` table must have the
  Row Level Security policies from the migration applied. Open My List →
  History to trigger a manual sync.
- **The GitHub Actions build fails on the first run** — that run is also the
  first full compile of the project, so read the Gradle log: any compile error
  is reported with a file and line. Fix, push, and it rebuilds. On failure the
  log is also committed to `ci-logs/` in the branch, with `ci-logs/errors.txt`
  summarising it.
- **`Invalid catalog definition: alias '…' is a reserved name`** — a version
  catalog alias may not contain the words `class`, `convention` or `extensions`.
  `compose-material3-window-size-class` had to become
  `compose-material3-windowsize`.
- **`Unresolved reference: util` in a `build.gradle.kts`** — inside a Kotlin DSL
  build script the bare name `java` is the Java plugin's extension accessor and
  shadows the `java` package. Add `import java.util.Properties` at the top and
  use `Properties()` rather than `java.util.Properties()`.
- **`KSTypeArgument.type should not have been null … STAR null` from every
  `kspDebugKotlin` task** — KSP 2 (any version whose string ends `-2.x.y`) is not
  supported by Dagger/Hilt before 2.52. Keep `hilt` in step with `ksp` in
  `gradle/libs.versions.toml`; the values are commented there.
- **`Smart cast to '…' is impossible, because '…' is a public API property
  declared in different module`** — Kotlin will not smart-cast a `val` declared
  in another Gradle module, even a `data class` property. Copy it into a local
  first: `val overview = episode.overview; if (!overview.isNullOrBlank()) …`.
- **`'return' is prohibited here`** — a bare `return` inside `withContext { }` or
  any other non-inline lambda does not compile. Label it: `return@runCatching`.
- **A CI step reports ✓ but nothing happened** — a step that pushes needs
  `permissions: contents: write` on its job, otherwise GitHub silently refuses
  the push and the step still shows a tick.
- **The APK builds but crashes the moment it opens** — this happened, and it is
  the reason the third CI job exists. `local.properties` contained
  `SUPABASE_URL=` with an empty value, so the build-time default was never
  applied, `BuildConfig.SUPABASE_URL` was `""`, and Retrofit threw
  `Expected URL scheme 'http' or 'https'` while Hilt was still assembling the
  object graph — before any UI could be drawn. `SupabaseConfig` now routes every
  base URL through a fallback host, so an unconfigured build always starts. If
  you hit a crash like this again, the app itself will now show you the stack
  trace on the next launch (see below).
- **The app shows "Velora closed unexpectedly"** — that screen *is* the crash
  report. It records the exception, app version, device and Android version.
  Use **Copy report** to take a copy, and **Continue anyway** to carry using the
  app; the report is cleared either way.
- **Shared-element transition fails to compile** — it is isolated in
  `app/src/main/java/com/velora/app/ui/VeloraRoot.kt`. Delete the
  `SharedTransitionLayout` wrapper and return `{ Modifier }` from
  `sharedPosterModifier`; the screens then work without the morph.

## Project layout

See the module list in `settings.gradle.kts`. Every module now ships real code:
`app`, `core:designsystem`, `core:common`, `core:domain`, `core:data`,
`core:network`, `core:player`, plus the `feature:splash`, `feature:auth`,
`feature:profiles`, `feature:home`, `feature:search`, `feature:details`,
`feature:mylist`, `feature:player`, `feature:downloads`,
`feature:notifications` and `feature:settings` modules. Outside the Gradle
build, `admin/` is the Next.js panel and `.github/workflows/` is CI.
