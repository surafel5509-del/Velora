// Velora — velora-stream-url Edge Function
//
// Generates signed, expiring playback URLs for our own hosted content
// (Bunny Stream, Mux or Cloudflare Stream). The Android app never sees
// provider API keys.
//
// Usage:
//   POST /functions/v1/velora-stream-url
//   { "videoId": "abc123", "provider": "bunny" }   // bunny | mux | cloudflare
//
// Secrets (only the ones for the provider you use):
//   BUNNY_ZONE, BUNNY_API_KEY
//   MUX_TOKEN_ID, MUX_TOKEN_SECRET
//   CF_ACCOUNT_ID

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

async function sha256Hex(input: string): Promise<string> {
  const buf = await crypto.subtle.digest(
    "SHA-256",
    new TextEncoder().encode(input),
  );
  return [...new Uint8Array(buf)]
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

/** Bunny Stream: signed URL valid for 4 hours. */
async function bunnySignedUrl(videoId: string): Promise<string> {
  const zone = Deno.env.get("BUNNY_ZONE");
  const key = Deno.env.get("BUNNY_API_KEY");
  if (!zone || !key) throw new Error("Bunny Stream is not configured");
  const expires = Math.floor(Date.now() / 1000) + 4 * 60 * 60;
  const token = await sha256Hex(`${expires}${videoId}${key}`);
  return `https://video.bunnycdn.com/${zone}/videos/${videoId}/play?token=${token}&expires=${expires}`;
}

/** Mux: create a signed playback ID (valid 24 hours) and return its URL. */
async function muxPlaybackUrl(videoId: string): Promise<string> {
  const tokenId = Deno.env.get("MUX_TOKEN_ID");
  const secret = Deno.env.get("MUX_TOKEN_SECRET");
  if (!tokenId || !secret) throw new Error("Mux is not configured");
  const auth = btoa(`${tokenId}:${secret}`);
  const res = await fetch(
    `https://api.mux.com/video/v1/assets/${videoId}/playback-ids`,
    {
      method: "POST",
      headers: {
        Authorization: `Basic ${auth}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ policy: "signed", expiration: "24h" }),
    },
  );
  if (!res.ok) throw new Error(`Mux error ${res.status}`);
  const data = await res.json();
  return `https://stream.mux.com/${data.data.id}.m3u8`;
}

/** Cloudflare Stream: direct HLS manifest URL for the video. */
function cloudflareUrl(videoId: string): string {
  const accountId = Deno.env.get("CF_ACCOUNT_ID");
  if (!accountId) throw new Error("Cloudflare Stream is not configured");
  return `https://customer-${accountId}.cloudflarestream.com/${videoId}/manifest.m3u8`;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return json({ error: "Method not allowed" }, 405);
  }

  try {
    const { videoId, provider } = await req.json();
    if (!videoId) return json({ error: "videoId is required" }, 400);

    let url: string;
    switch (String(provider ?? "bunny").toLowerCase()) {
      case "mux":
        url = await muxPlaybackUrl(videoId);
        break;
      case "cloudflare":
        url = cloudflareUrl(videoId);
        break;
      case "bunny":
      default:
        url = await bunnySignedUrl(videoId);
        break;
    }
    return json({ url });
  } catch (e) {
    return json({ error: String(e) }, 500);
  }
});
