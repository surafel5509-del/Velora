// Velora — velora-framextv-proxy Edge Function
//
// Proxies the frameXTV public catalog API (unofficial, community-discovered).
// These endpoints may change; this proxy isolates the Android app from
// those changes. Used as a fallback for catalog data.
//
// Usage:
//   GET /functions/v1/velora-framextv-proxy?path=/api/home
//   GET /functions/v1/velora-framextv-proxy?path=/api/search&q=arrival
//   GET /functions/v1/velora-framextv-proxy?path=/api/details/457332
//   GET /functions/v1/velora-framextv-proxy?path=/api/season/457332/1
//
// Optional secret: FRAMEXTV_API_KEY

const FRAMEXTV_BASE = "https://api.framextv.tech";

const ALLOWED_PREFIXES = [
  "/api/home",
  "/api/search",
  "/api/details/",
  "/api/season/",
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
  if (
    !path ||
    !ALLOWED_PREFIXES.some((p) => path === p || path.startsWith(p))
  ) {
    return json({ error: "Path not allowed" }, 400);
  }

  const params = new URLSearchParams(url.searchParams);
  params.delete("path");
  const query = params.toString();
  const target = `${FRAMEXTV_BASE}${path}${query ? `?${query}` : ""}`;

  const headers: Record<string, string> = { Accept: "application/json" };
  const apiKey = Deno.env.get("FRAMEXTV_API_KEY");
  if (apiKey) headers["X-API-Key"] = apiKey;

  try {
    const res = await fetch(target, { headers });
    const data = await res.json();
    return json(data, res.status);
  } catch (e) {
    return json({ error: "frameXTV request failed", detail: String(e) }, 502);
  }
});
