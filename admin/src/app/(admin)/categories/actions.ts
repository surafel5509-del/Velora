"use server";

import { revalidatePath } from "next/cache";
import { adminClient } from "@/lib/supabase/admin";
import type { ActionResult } from "../movies/actions";

/** Turns a name into a URL-safe slug. */
function slugify(value: string): string {
  return value
    .toLowerCase()
    .trim()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "");
}

/** Creates or updates a category. */
export async function saveCategory(
  _prev: ActionResult | null,
  formData: FormData,
): Promise<ActionResult> {
  const id = String(formData.get("id") ?? "").trim();
  const name = String(formData.get("name") ?? "").trim();
  const slugInput = String(formData.get("slug") ?? "").trim();
  const description = String(formData.get("description") ?? "").trim();
  const sortOrder = Number.parseInt(String(formData.get("sort_order") ?? "0"), 10);

  if (!name) return { ok: false, message: "A name is required." };
  const slug = slugInput || slugify(name);
  if (!slug) return { ok: false, message: "Could not derive a slug from that name." };

  const payload = {
    name,
    slug,
    description: description || null,
    sort_order: Number.isFinite(sortOrder) ? sortOrder : 0,
  };

  const client = adminClient();
  const result = id
    ? await client.from("velora_categories").update(payload).eq("id", id)
    : await client.from("velora_categories").insert(payload);
  if (result.error) return { ok: false, message: result.error.message };
  revalidatePath("/categories");
  return { ok: true, message: id ? "Category updated." : "Category added." };
}

/** Deletes a category. */
export async function deleteCategory(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  if (!id) return;
  await adminClient().from("velora_categories").delete().eq("id", id);
  revalidatePath("/categories");
}
