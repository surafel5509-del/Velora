# Velora — Supabase backend setup

Velora gets everything from Supabase: accounts, profiles, My List, preferences,
catalogue metadata, watch progress, notifications and account deletion. **No
secret keys ever ship in the Android app** — the TMDB key and the service-role
key live only in Edge Function secrets and the admin panel.

> **Velora ships no demo content.** Until this setup is done, the app shows a
> "connect your backend" screen with these same steps. That is deliberate: the
> catalogue you see is the catalogue you are licensed to stream.

Allow about 20 minutes. You need a Supabase account (the free tier is enough)
and, for catalogue metadata, a TMDB API key.

## 0. Already deployed (this repository's own backend)

Velora's backend has already been deployed to the Supabase project
**my-ai-phone** (ref `jalsglwgpibndemurkmv`, eu-west-1):

| Object | Names |
| --- | --- |
| Tables | `velora_profiles`, `velora_movies`, `velora_series`, `velora_episodes`, `velora_my_list`, `velora_watch_history`, `velora_watch_progress`, `velora_categories`, `velora_banners`, `velora_notifications`, `velora_user_preferences`, `velora_deletion_requests` |
| Storage buckets | `velora_avatars`, `velora_posters`, `velora_backdrops`, `velora_subtitles` (public read), `velora_downloads` (private) |
| Edge Functions | `velora-tmdb-proxy`, `velora-framextv-proxy`, `velora-stream-url`, `velora-delete-account`, `velora-notifications` |
| Secrets | `TMDB_API_KEY` (set; server-side only, never in the APK) |
| Realtime | `velora_notifications`, `velora_watch_progress` in the `supabase_realtime` publication |

Project URL: `https://jalsglwgpibndemurkmv.supabase.co`

Every object carries a `velora_` prefix on purpose — see "Why everything is
prefixed" below. Nothing that already existed in that project was modified: its
own `profiles` table, its `handle_new_user` / `touch_updated_at` routines and
its `delete-account`, `ai-chat` and `ai-models` Edge Functions were left exactly
as they were.

### Why everything is prefixed

The project already contained objects Velora also wanted to use:

| Velora wanted | Already present |
| --- | --- |
| `profiles` table | `public.profiles`, in use, with rows in it |
| `handle_new_user`, `touch_updated_at` routines | both already defined |
| `delete-account` Edge Function | already deployed and active |

Rather than rename or overwrite anything that was already there, every Velora
object is namespaced `velora_`. If you deploy to a project of your own, the same
migration works unchanged and simply creates `velora_`-prefixed objects.

### The app is already wired to it

`core/network/build.gradle.kts` defaults `SUPABASE_URL` and `SUPABASE_ANON_KEY`
to this project, so both an Android Studio build and the CI APK connect to it
with no configuration at all. The anon key is publishable by design — Supabase
documents it as safe in a client, and Row Level Security is the real boundary,
enabled with policies on all twelve tables. The service_role and TMDB keys are
secrets and live only in Edge Function secrets.

To point the app at a different project instead, copy `local.properties.example`
to `local.properties` and set the two values there. Anything set there wins over
the built-in defaults, and a blank value is treated as unset rather than as an
empty string.

### Verifying it

With the defaults in place, the app should show the welcome and sign-in screens
rather than the "connect your backend" notice. Create an account and the
`velora_profiles` and `velora_user_preferences` rows are created automatically by
the `velora_on_auth_user_created` trigger.

## 1. Create the project

1. Go to [supabase.com](https://supabase.com) → **New project**.
2. Pick a region close to your viewers and set a database password.
3. When it is ready, note two values from **Project Settings → API**:
   - **Project URL** — `https://<ref>.supabase.co`
   - **anon public** key — a long JWT. This key is *publishable by design*;
     Row Level Security is what protects the data.
4. Keep the **service_role** key secret. It is used only by Edge Functions
   and the admin panel, never by the app.

## 2. Run the SQL migration

1. Open **SQL Editor → New query** in the Supabase dashboard.
2. Paste the whole of `supabase/migrations/001_initial_schema.sql` and run it.
   (Or use the CLI: `supabase link --project-ref <ref>` then `supabase db push`.)
3. That creates:
   - tables — `profiles`, `movies`, `series`, `episodes`, `categories`,
     `my_list`, `watch_history`, `watch_progress`, `user_preferences`,
     `banners`, `notifications`, `deletion_requests`
   - Row Level Security policies — users can only ever read or write their own
     rows; the catalogue is publicly readable; writes to the catalogue need the
     service role
   - the `on_auth_user_created` trigger, which gives every new account an owner
     profile and a preferences row automatically
   - the storage buckets — `avatars`, `posters`, `backdrops`, `subtitles`
     (public read) and `downloads` (private)
   - Realtime publications for `notifications` and `watch_progress`
   - seven category names (no films, no sample titles — the catalogue tables
     start empty on purpose)

## 3. Enable the Auth providers

**Authentication → Providers**

- **Email** — on by default. Leave *Confirm email* on for production; turn it
  off while developing so sign-up returns a session immediately.
- **Google** — enable it and paste your Google OAuth Client ID and Secret
  (created in the Google Cloud console). Velora opens the system browser and
  comes back to the app through the deep link below.
- **Phone** — enable it and configure an SMS provider (Twilio, MessageBird,
  Vonage…). Ethiopian numbers are normalised to `+251…` by the app before the
  code is requested.

**Authentication → URL Configuration**

- Site URL: `https://velora.app` (or your own domain)
- Additional redirect URLs: add **`velora://login-callback`** — this is the
  deep link the Android app registers for the Google sign-in return trip.
  (`supabase/config.toml` already lists it for local development.)

## 4. Deploy the Edge Functions

Install the [Supabase CLI](https://supabase.com/docs/guides/cli), then from the
repository root:

```bash
supabase link --project-ref <your-ref>
supabase functions deploy tmdb-proxy
supabase functions deploy framextv-proxy
supabase functions deploy stream-url
supabase functions deploy delete-account
supabase functions deploy notifications
```

Set the secrets (**Edge Functions → Secrets**, or `supabase secrets set`):

| Secret | Used by | Notes |
| --- | --- | --- |
| `TMDB_API_KEY` | tmdb-proxy | From themoviedb.org → Settings → API (v3 auth). **Never in the Android app.** |
| `FRAMEXTV_API_KEY` | framextv-proxy | Optional, only if your frameXTV deployment needs one |
| `BUNNY_ZONE` / `BUNNY_API_KEY` | stream-url | Only if you host your own content on Bunny Stream |
| `MUX_TOKEN_ID` / `MUX_TOKEN_SECRET` | stream-url | Only if you use Mux |
| `CF_ACCOUNT_ID` + Cloudflare credentials | stream-url | Only if you use Cloudflare Stream |

`SUPABASE_URL`, `SUPABASE_ANON_KEY` and `SUPABASE_SERVICE_ROLE_KEY` are injected
into the functions automatically by the platform — you do not set those.

The TMDB proxy only forwards an allow-list of read-only paths, so a leaked anon
key cannot be used to spend your TMDB quota on arbitrary requests.

## 5. Point the Android app at your project

1. Copy `local.properties.example` to `local.properties` (already git-ignored).
2. Fill in:

   ```properties
   SUPABASE_URL=https://<your-ref>.supabase.co
   SUPABASE_ANON_KEY=<your anon public key>
   ```

3. Sync Gradle and run the app. Sign up with an email and password, or with a
   phone number. The anon key is safe in the app; RLS is the security boundary.

> Never paste these values into a chat, an issue or a commit. `local.properties`
> is in `.gitignore` — keep it that way.

## 6. Add your content

Velora has nothing to show until you publish something. Two options:

- **Catalogue metadata** — the app reads TMDB through `tmdb-proxy`, so as soon
  as `TMDB_API_KEY` is set, Home and Search are populated with film and series
  metadata. Playback still only works for content you own or are licensed to
  stream: point a title at a frameXTV embed or at a signed stream URL from
  `stream-url`.
- **Curated titles** — insert rows into `movies` / `series` with
  `is_published = true`. The admin panel does this for you; see step 8.

## 7. Public deletion-request page

`web/delete-account.html` is a standalone page that inserts into
`deletion_requests` (RLS allows anonymous inserts and nothing else). Fill in
`SUPABASE_URL` / `SUPABASE_ANON_KEY` at the top of its script, then host it
anywhere static at e.g. `https://velora.app/delete-account`. The in-app
**Settings → Delete account** flow calls the `delete-account` Edge Function
directly; this page exists so people can also request deletion from a browser,
which app stores require.

## 8. Run the admin panel

The Next.js panel in `admin/` manages the catalog, users, notifications and
analytics. It talks to Supabase with the **service-role key, on the server
only**.

1. Get the **service_role** key from Project Settings → API. It bypasses Row
   Level Security, so treat it like a root password: server-side only, never in
   the Android app, never in Git, never in a `NEXT_PUBLIC_` variable.
2. Create an admin account: Authentication → Users → *Add user*, with an email
   and password you control.
3. Run the panel:

   ```bash
   cd admin
   cp .env.example .env.local
   ```

   then fill in `.env.local`:

   ```properties
   SUPABASE_URL=https://<your-ref>.supabase.co
   SUPABASE_SERVICE_ROLE_KEY=<service_role key>
   SUPABASE_ANON_KEY=<anon public key>
   ADMIN_EMAILS=you@example.com
   ```

4. ```bash
   npm install && npm run dev```, then open http://localhost:3100 and sign in
   with the account from step 2. If the address is not in `ADMIN_EMAILS` the
   panel refuses it, even with a valid password.
5. Check `GET /api/health` returns `"configured": true`.

From here you can add movies and series, attach episode streams, subtitle URLs
and skip-intro timings, publish categories and Home banners, inspect users and
send broadcast notifications. See [../admin/README.md](../admin/README.md).

## 9. Build the app in CI

`.github/workflows/android.yml` builds the APK on every push, so you can get an
installable build without a local Android SDK. To have that APK pre-wired to
your project, add two repository **variables** under Settings → Secrets and
variables → Actions → Variables:

| Variable | Value |
| --- | --- |
| `SUPABASE_URL` | `https://<your-ref>.supabase.co` |
| `SUPABASE_ANON_KEY` | your anon public key |

Do **not** add the service-role key or the TMDB key there.

## 10. Verify

- **Table Editor** → all twelve tables exist and are empty.
- **Authentication → Users** → sign up from the app; a row appears in
  `profiles` (with `is_owner = true`) and in `user_preferences`, created by the
  signup trigger.
- **Authentication → Policies** → every user table shows an RLS policy; try
  reading `my_list` with the anon key and no session — you get an empty array.
- **Edge Functions** → with a signed-in user's JWT:
  `GET /functions/v1/tmdb-proxy?path=/movie/popular` returns TMDB JSON.
- **Storage** → five buckets exist, `downloads` is private.
- In the app: create a second profile, set a 4-digit parental PIN on it,
  switch away and back — the PIN is required. Add a title to My List, sign out,
  sign in again — it comes back from Postgres.
- Send a broadcast from the admin panel's Notifications screen — the bell on
  Home shows a badge and the notification appears in the list.
- Play something for a minute, then open My List → History on a second device
  signed in to the same account — the entry is there.
