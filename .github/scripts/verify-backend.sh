#!/bin/sh
# ---------------------------------------------------------------------------
# Proves the deployed Supabase backend actually works, from a machine that has
# internet access.
#
# The sandbox this app was written in cannot reach supabase.co, so the backend
# could only be inspected through the Supabase management API -- deployed, yes,
# but never actually called. This closes that gap: it calls the real endpoints
# and fails the job if the catalog does not come back.
#
# Only the publishable anon key is used. It is safe to print: Supabase documents
# it as public, and Row Level Security is the actual boundary.
# ---------------------------------------------------------------------------
set -e

BASE="https://jalsglwgpibndemurkmv.supabase.co"
ANON="eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImphbHNnbHdncGlibmRlbXVya212Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTcxNjg2NDksImV4cCI6MjExMjc0NDY0OX0.-9Om21W6tRUONWLAo3bp5K3HQO459BX29QPBj3L82fk"

OUT="${GITHUB_WORKSPACE:-.}/build-logs/07-backend-check.txt"
mkdir -p "$(dirname "$OUT")"
: > "$OUT"
note() { echo "$1"; echo "$1" >> "$OUT"; }

note "== deployed backend: $BASE =="

# -- 1. the catalog proxy must return real TMDB titles ----------------------
code=$(curl -s -o /tmp/tmdb.json -w "%{http_code}" \
  -H "apikey: $ANON" -H "Authorization: Bearer $ANON" \
  "$BASE/functions/v1/velora-tmdb-proxy?path=/trending/all/day")
note "velora-tmdb-proxy HTTP $code"
if [ "$code" != "200" ]; then
  note "FAIL: expected 200. Body:"
  head -c 400 /tmp/tmdb.json >> "$OUT" 2>&1 || true
  cat "$OUT"
  exit 1
fi

if ! python3 - /tmp/tmdb.json <<'PYJSON'
import json, sys
d = json.load(open(sys.argv[1]))
if "results" not in d:
    print("FAIL: no 'results' key:", str(d)[:300]); raise SystemExit(1)
print("TMDB returned", len(d["results"]), "titles")
for r in d["results"][:5]:
    print("  -", r.get("title") or r.get("name"))
PYJSON
then
  note "FAIL: the TMDB proxy did not return any titles (is TMDB_API_KEY set?)"
  cat "$OUT"
  exit 1
fi
note "TMDB catalog OK"

# -- 2. RLS must hide other people's rows from anon -------------------------
code=$(curl -s -o /tmp/rls.txt -w "%{http_code}" \
  -H "apikey: $ANON" -H "Authorization: Bearer $ANON" \
  "$BASE/rest/v1/velora_profiles?select=*")
note "velora_profiles as anon: HTTP $code, body $(head -c 120 /tmp/rls.txt)"
if [ "$code" = "200" ] && [ "$(cat /tmp/rls.txt)" != "[]" ]; then
  note "FAIL: anon could read velora_profiles rows -- RLS is not holding"
  cat "$OUT"
  exit 1
fi
note "RLS holds: anon sees no profiles"

# -- 3. the seeded catalog must be publicly readable -------------------------
code=$(curl -s -o /tmp/cat.json -w "%{http_code}" \
  -H "apikey: $ANON" -H "Authorization: Bearer $ANON" \
  "$BASE/rest/v1/velora_categories?select=name,slug")
note "velora_categories as anon: HTTP $code"
if [ "$code" != "200" ]; then
  note "FAIL: the public catalog should be readable. Body:"
  head -c 400 /tmp/cat.json >> "$OUT" 2>&1 || true
  cat "$OUT"
  exit 1
fi
note "categories: $(head -c 300 /tmp/cat.json)"

# -- publish ---------------------------------------------------------------
if [ -n "$GITHUB_STEP_SUMMARY" ]; then
  {
    echo "### Deployed backend, called for real"
    echo '```'
    cat "$OUT"
    echo '```'
  } >> "$GITHUB_STEP_SUMMARY"
fi

note "backend verified end to end"
exit 0
