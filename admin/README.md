# VELORA admin

The back office for VELORA: catalog, users, notifications and analytics.

It is a Next.js 15 (App Router) application that talks to your Supabase project
with the **service-role key, on the server only**. Nothing in this folder ships
to the Android app, and no `NEXT_PUBLIC_` variable ever carries a secret.

## What it does

| Section | What you can do |
| --- | --- |
| Dashboard | User counts, catalog size, most-watched titles, newest sign-ups |
| Movies | Add, edit, publish/unpublish and delete movies, incl. stream and trailer URLs |
| Series & episodes | Add series, then manage each episode's stream, subtitles and skip-intro timings |
| Categories | The genre rows on the Home screen, with sort order |
| Banners | Home hero banners with scheduling windows |
| Users | Every Auth account, its profiles, and a complete delete (Auth + rows + Storage) |
| Notifications | Broadcast to everyone, or target one user, with a deep-link target |

## Running it locally

```bash
cd admin
cp .env.example .env.local     # then fill it in
npm install
npm run dev                    # http://localhost:3100
```

## Environment

| Variable | Where it comes from | Notes |
| --- | --- | --- |
| `SUPABASE_URL` | Project Settings -> API | `https://<ref>.supabase.co` |
| `SUPABASE_SERVICE_ROLE_KEY` | Project Settings -> API -> `service_role` | **Server only. Bypasses RLS.** |
| `SUPABASE_ANON_KEY` | Project Settings -> API | Used only to sign the admin in |
| `ADMIN_EMAILS` | You | Comma-separated allow-list. Everyone else is refused |
| `ADMIN_HEALTH_TOKEN` | You, optional | Enables the DB round trip in `/api/health` |

The panel refuses to do anything until the required values are present, and says
exactly which one is missing.

## How sign-in works

1. The email and password go to Supabase Auth (`/auth/v1/token`) **from the
   server**.
2. The returned access token is checked against `ADMIN_EMAILS`.
3. Only then is it stored in an `httpOnly`, `sameSite=lax` cookie.
4. Every page re-verifies the token against Supabase before rendering.

So a valid end-user account cannot get in -- the address must also be on the
allow-list.

## Security notes

- The service-role client lives in `src/lib/supabase/admin.ts`, which starts with
  `import "server-only"`. Importing it from a client component is a **build
  error**, which is what keeps the key out of the browser bundle.
- `.env.local` is git-ignored. Never commit it, and never put the service-role
  key in the Android app or in a `NEXT_PUBLIC_` variable.
- `robots` is set to `noindex` on every page.

## Deploying

Any Node host works (Vercel, Render, Fly, your own box). Set the same
environment variables in the host's secret store and deploy the `admin/` folder
as the project root:

```bash
npm run build && npm start
```

## Health check

`GET /api/health` returns `200` with:

```json
{ "service": "velora-admin", "status": "ok", "configured": true, "missing": [] }
```

With `ADMIN_HEALTH_TOKEN` set, `GET /api/health?token=<token>` additionally
performs a real database round trip and reports `"database": "ok"`.
