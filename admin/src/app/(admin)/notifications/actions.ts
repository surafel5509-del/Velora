"use server";

import { revalidatePath } from "next/cache";
import { adminClient } from "@/lib/supabase/admin";
import type { ActionResult } from "../movies/actions";

/**
 * Sends a notification.
 *
 * Leave "user id" blank to broadcast to every account (the app reads rows with
 * a null user_id as broadcasts). Filling it in targets one user.
 */
export async function sendNotification(
  _prev: ActionResult | null,
  formData: FormData,
): Promise<ActionResult> {
  const title = String(formData.get("title") ?? "").trim();
  const body = String(formData.get("body") ?? "").trim();
  const imageUrl = String(formData.get("image_url") ?? "").trim();
  const userId = String(formData.get("user_id") ?? "").trim();
  const target = String(formData.get("target") ?? "").trim();
  const mediaId = String(formData.get("media_id") ?? "").trim();

  if (!title) return { ok: false, message: "A title is required." };

  const data: Record<string, string | null> = {};
  if (target) data.target = target;
  if (mediaId) data.media_id = mediaId;

  const payload = {
    user_id: userId || null,
    title,
    body: body || null,
    image_url: imageUrl || null,
    data: Object.keys(data).length > 0 ? data : null,
    is_read: false,
  };

  const { error } = await adminClient().from("velora_notifications").insert(payload);
  if (error) return { ok: false, message: error.message };
  revalidatePath("/notifications");
  return {
    ok: true,
    message: userId ? "Notification sent to that user." : "Broadcast sent to every user.",
  };
}

/** Deletes a notification row. */
export async function deleteNotification(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  if (!id) return;
  await adminClient().from("velora_notifications").delete().eq("id", id);
  revalidatePath("/notifications");
}
