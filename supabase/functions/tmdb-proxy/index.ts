// Velora — velora-tmdb-proxy Edge Function
//
// Securely proxies TMDB API calls so the TMDB API key never ships in the
// Android app. Only an allowlist of read-only catalog paths is forwarded.
//
// Usage:
//   GET /functions/v1/velora-tmdb-proxy?path=/movie/popular&page=1
//   GET /functions/v1/velora-tmdb-proxy?path=/search/movie&query=arrival
//
// Required secret: TMDB_API_KEY

const TMDB_BASE = "https://api.themoviedb.org/3";

// Read-only catalog paths the app is allowed to call.
const ALLOWED_PREFIXES = [
  "/movie/",
  "/tv/",
  "/search/",
  "/genre/",
  "/trending/",
  "/person/",
  "/discover/",
  "/configuration",
];

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "GET") {
    return json({ error: "Method not allowed" }, 405);
  }

  const url = new URL(req.url);
  const path = url.searchParams.get("path") ?? "";
  if (!path || !ALLOWED_PREFIXES.some((p) => path.startsWith(p))) {
    return json({ error: "Path not allowed" }, 400);
  }

  const apiKey = Deno.env.get("TMDB_API_KEY");
  if (!apiKey) {
    return json({ error: "TMDB_API_KEY is not configured" }, 500);
  }

  // Forward all query params except our own `path`, adding the API key.
  const params = new URLSearchParams(url.searchParams);
  params.delete("path");
  params.set("api_key", apiKey);

  const target = `${TMDB_BASE}${path}?${params.toString()}`;
  try {
    const res = await fetch(target, {
      headers: { Accept: "application/json" },
    });
    const data = await res.json();
    return json(data, res.status);
  } catch (e) {
    return json({ error: "TMDB request failed", detail: String(e) }, 502);
  }
});
