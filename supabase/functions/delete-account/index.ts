// Velora — velora-delete-account Edge Function
//
// Permanently deletes the authenticated user's account:
//   1. Storage files (velora_avatars/{userId}/..., velora_downloads/{userId}/...)
//   2. Postgres rows (velora_watch_progress, velora_watch_history, velora_my_list,
//      velora_notifications, velora_user_preferences, velora_profiles)
//   3. The Supabase Auth user itself (via the service role)
//
// Usage:
//   POST /functions/v1/velora-delete-account
//   Authorization: Bearer <user JWT>
//
// Required secrets: SUPABASE_URL, SUPABASE_ANON_KEY, SUPABASE_SERVICE_ROLE_KEY
// (SUPABASE_URL / SUPABASE_ANON_KEY / SUPABASE_SERVICE_ROLE_KEY are injected
// automatically by the Supabase platform.)

import { createClient } from "jsr:@supabase/supabase-js@2";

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

async function clearBucket(
  admin: ReturnType<typeof createClient>,
  bucket: string,
  userId: string,
): Promise<void> {
  const { data: files } = await admin.storage.from(bucket).list(userId);
  if (files && files.length > 0) {
    await admin.storage
      .from(bucket)
      .remove(files.map((f) => `${userId}/${f.name}`));
  }
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return json({ error: "Method not allowed" }, 405);
  }

  const authHeader = req.headers.get("Authorization");
  if (!authHeader) {
    return json({ error: "Missing Authorization header" }, 401);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL")!;
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

  // Verify the caller's JWT and resolve the user.
  const userClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authHeader } },
  });
  const { data: { user }, error: userError } = await userClient.auth.getUser();
  if (userError || !user) {
    return json({ error: "Invalid or expired token" }, 401);
  }
  const userId = user.id;
  const admin = createClient(supabaseUrl, serviceKey);

  // The app requires a typed confirmation before it will call this endpoint;
  // accept it in the body and log nothing about it beyond the fact it was sent.
  let confirmation = "";
  try {
    const body = await req.json();
    confirmation = typeof body?.confirmation === "string" ? body.confirmation : "";
  } catch {
    confirmation = "";
  }
  if (confirmation !== "DELETE" && confirmation !== "DELETE MY ACCOUNT") {
    return json(
      { success: false, message: "Type DELETE to confirm account deletion." },
      400,
    );
  }

  // 1. Storage files.
  await clearBucket(admin, "velora_avatars", userId);
  await clearBucket(admin, "velora_downloads", userId);

  // 2. Postgres rows.
  await admin.from("velora_watch_progress").delete().eq("user_id", userId);
  await admin.from("velora_watch_history").delete().eq("user_id", userId);
  await admin.from("velora_my_list").delete().eq("user_id", userId);
  await admin.from("velora_notifications").delete().eq("user_id", userId);
  await admin.from("velora_user_preferences").delete().eq("user_id", userId);
  await admin.from("velora_profiles").delete().eq("user_id", userId);

  // 3. The Auth user.
  const { error: deleteError } = await admin.auth.admin.deleteUser(userId);
  if (deleteError) {
    return json(
      { error: "Failed to delete auth user", detail: deleteError.message },
      500,
    );
  }

  return json({
    success: true,
    message: "Account permanently deleted.",
    deleted: {
      storage: ["avatars/" + userId, "downloads/" + userId],
      tables: [
        "velora_profiles",
        "velora_my_list",
        "velora_watch_history",
        "velora_watch_progress",
        "velora_user_preferences",
        "velora_notifications",
      ],
      authUser: userId,
    },
  });
});
