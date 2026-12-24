// Velora — velora-notifications Edge Function
//
// Creates new-release notifications in the `velora_notifications` table (delivered
// to the app via Realtime + FCM). Called by the admin panel or a cron job
// with the service role key in the `x-service-key` header.
//
// Usage:
//   POST /functions/v1/velora-notifications
//   x-service-key: <SUPABASE_SERVICE_ROLE_KEY>
//   { "title": "New release", "body": "New episodes are now streaming",
//     "userIds": ["<uuid>", ...], "data": { "tmdbId": 457332 } }
//
// Omit `userIds` (or pass an empty array) for a broadcast notification.

import { createClient } from "jsr:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type, x-service-key",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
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
  if (req.method !== "POST") {
    return json({ error: "Method not allowed" }, 405);
  }

  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  if (req.headers.get("x-service-key") !== serviceKey) {
    return json({ error: "Forbidden" }, 403);
  }

  const { title, body, userIds, data } = await req.json();
  if (!title) return json({ error: "title is required" }, 400);

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, serviceKey);
  const rows = Array.isArray(userIds) && userIds.length > 0
    ? userIds.map((id: string) => ({
      user_id: id,
      title,
      body: body ?? null,
      data: data ?? {},
    }))
    : [{ user_id: null, title, body: body ?? null, data: data ?? {} }];

  const { error } = await admin.from("velora_notifications").insert(rows);
  if (error) return json({ error: error.message }, 500);
  return json({ success: true, count: rows.length });
});
