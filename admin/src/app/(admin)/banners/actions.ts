"use server";

import { revalidatePath } from "next/cache";
import { adminClient } from "@/lib/supabase/admin";
import type { ActionResult } from "../movies/actions";

function text(formData: FormData, key: string): string | null {
  const value = String(formData.get(key) ?? "").trim();
  return value === "" ? null : value;
}

/** Creates or updates a home banner. */
export async function saveBanner(
  _prev: ActionResult | null,
  formData: FormData,
): Promise<ActionResult> {
  const id = String(formData.get("id") ?? "").trim();
  const title = String(formData.get("title") ?? "").trim();
  const imageUrl = String(formData.get("image_url") ?? "").trim();
  if (!title || !imageUrl) {
    return { ok: false, message: "A title and an image URL are required." };
  }
  const sortOrder = Number.parseInt(String(formData.get("sort_order") ?? "0"), 10);

  const payload = {
    title,
    subtitle: text(formData, "subtitle"),
    image_url: imageUrl,
    target_media_id: text(formData, "target_media_id"),
    cta_label: text(formData, "cta_label"),
    sort_order: Number.isFinite(sortOrder) ? sortOrder : 0,
    is_active: formData.get("is_active") === "on",
    starts_at: text(formData, "starts_at"),
    ends_at: text(formData, "ends_at"),
  };

  const client = adminClient();
  const result = id
    ? await client.from("velora_banners").update(payload).eq("id", id)
    : await client.from("velora_banners").insert(payload);
  if (result.error) return { ok: false, message: result.error.message };
  revalidatePath("/banners");
  return { ok: true, message: id ? "Banner updated." : "Banner added." };
}

/** Activates or deactivates a banner. */
export async function toggleBannerActive(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  const next = String(formData.get("next") ?? "") === "true";
  if (!id) return;
  await adminClient().from("velora_banners").update({ is_active: next }).eq("id", id);
  revalidatePath("/banners");
}

/** Deletes a banner. */
export async function deleteBanner(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  if (!id) return;
  await adminClient().from("velora_banners").delete().eq("id", id);
  revalidatePath("/banners");
}
