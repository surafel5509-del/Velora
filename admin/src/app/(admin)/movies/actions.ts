"use server";

import { revalidatePath } from "next/cache";
import { adminClient } from "@/lib/supabase/admin";

export interface ActionResult {
  ok: boolean;
  message: string;
}

/** Reads a trimmed string field, or null when blank. */
function text(formData: FormData, key: string): string | null {
  const value = String(formData.get(key) ?? "").trim();
  return value === "" ? null : value;
}

/** Reads an integer field, or null when blank. */
function int(formData: FormData, key: string): number | null {
  const value = String(formData.get(key) ?? "").trim();
  if (value === "") return null;
  const parsed = Number.parseInt(value, 10);
  return Number.isFinite(parsed) ? parsed : null;
}

/** Creates or updates a movie row. */
export async function saveMovie(
  _prev: ActionResult | null,
  formData: FormData,
): Promise<ActionResult> {
  const id = text(formData, "id");
  const tmdbId = int(formData, "tmdb_id");
  const title = text(formData, "title");

  if (tmdbId === null || !title) {
    return { ok: false, message: "TMDB id and title are required." };
  }

  const genresRaw = text(formData, "genres");
  const ratingRaw = text(formData, "rating");
  const payload = {
    tmdb_id: tmdbId,
    title,
    overview: text(formData, "overview"),
    poster_path: text(formData, "poster_path"),
    backdrop_path: text(formData, "backdrop_path"),
    release_date: text(formData, "release_date"),
    runtime_minutes: int(formData, "runtime_minutes"),
    genres: genresRaw ? genresRaw.split(",").map((g) => g.trim()).filter(Boolean) : null,
    rating: ratingRaw ? Number(ratingRaw) : null,
    stream_url: text(formData, "stream_url"),
    trailer_key: text(formData, "trailer_key"),
    is_published: formData.get("is_published") === "on",
  };

  const client = adminClient();
  const result = id
    ? await client.from("velora_movies").update(payload).eq("id", id)
    : await client.from("velora_movies").insert(payload);

  if (result.error) return { ok: false, message: result.error.message };

  revalidatePath("/movies");
  return { ok: true, message: id ? "Movie updated." : "Movie added." };
}

/** Deletes a movie row. */
export async function deleteMovie(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  if (!id) return;
  await adminClient().from("velora_movies").delete().eq("id", id);
  revalidatePath("/movies");
}

/** Publishes or unpublishes a movie in one click. */
export async function toggleMoviePublished(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  const next = String(formData.get("next") ?? "") === "true";
  if (!id) return;
  await adminClient().from("velora_movies").update({ is_published: next }).eq("id", id);
  revalidatePath("/movies");
}
