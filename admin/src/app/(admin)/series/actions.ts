"use server";

import { revalidatePath } from "next/cache";
import { adminClient } from "@/lib/supabase/admin";
import type { ActionResult } from "../movies/actions";

function text(formData: FormData, key: string): string | null {
  const value = String(formData.get(key) ?? "").trim();
  return value === "" ? null : value;
}

function int(formData: FormData, key: string): number | null {
  const value = String(formData.get(key) ?? "").trim();
  if (value === "") return null;
  const parsed = Number.parseInt(value, 10);
  return Number.isFinite(parsed) ? parsed : null;
}

/** Creates or updates a series row. */
export async function saveSeries(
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
    first_air_date: text(formData, "first_air_date"),
    genres: genresRaw ? genresRaw.split(",").map((g) => g.trim()).filter(Boolean) : null,
    rating: ratingRaw ? Number(ratingRaw) : null,
    trailer_key: text(formData, "trailer_key"),
    is_published: formData.get("is_published") === "on",
  };

  const client = adminClient();
  const result = id
    ? await client.from("velora_series").update(payload).eq("id", id)
    : await client.from("velora_series").insert(payload);
  if (result.error) return { ok: false, message: result.error.message };
  revalidatePath("/series");
  return { ok: true, message: id ? "Series updated." : "Series added." };
}

/** Deletes a series (its episodes go with it via the foreign key). */
export async function deleteSeries(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  if (!id) return;
  await adminClient().from("velora_episodes").delete().eq("series_id", id);
  await adminClient().from("velora_series").delete().eq("id", id);
  revalidatePath("/series");
}

/** Creates or updates one episode. */
export async function saveEpisode(
  _prev: ActionResult | null,
  formData: FormData,
): Promise<ActionResult> {
  const id = text(formData, "id");
  const seriesId = text(formData, "series_id");
  const season = int(formData, "season_number");
  const episode = int(formData, "episode_number");
  if (!seriesId || season === null || episode === null) {
    return { ok: false, message: "Series, season number and episode number are required." };
  }

  const payload = {
    series_id: seriesId,
    season_number: season,
    episode_number: episode,
    title: text(formData, "title"),
    overview: text(formData, "overview"),
    still_path: text(formData, "still_path"),
    duration_minutes: int(formData, "duration_minutes"),
    air_date: text(formData, "air_date"),
    stream_url: text(formData, "stream_url"),
    subtitle_url: text(formData, "subtitle_url"),
    intro_start_seconds: int(formData, "intro_start_seconds"),
    intro_end_seconds: int(formData, "intro_end_seconds"),
  };

  const client = adminClient();
  const result = id
    ? await client.from("velora_episodes").update(payload).eq("id", id)
    : await client.from("velora_episodes").insert(payload);
  if (result.error) return { ok: false, message: result.error.message };
  revalidatePath(`/series/${seriesId}`);
  return { ok: true, message: id ? "Episode updated." : "Episode added." };
}

/** Deletes one episode. */
export async function deleteEpisode(formData: FormData): Promise<void> {
  const id = String(formData.get("id") ?? "");
  const seriesId = String(formData.get("series_id") ?? "");
  if (!id) return;
  await adminClient().from("velora_episodes").delete().eq("id", id);
  if (seriesId) revalidatePath(`/series/${seriesId}`);
}
