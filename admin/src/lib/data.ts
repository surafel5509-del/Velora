import "server-only";

import { adminClient } from "@/lib/supabase/admin";
import type {
  AdminUser,
  BannerRow,
  CategoryRow,
  DashboardStats,
  EpisodeRow,
  MovieRow,
  NotificationRow,
  ProfileRow,
  SeriesRow,
} from "@/lib/types";

/**
 * Every read and write the panel performs.
 *
 * All of it runs on the server through the service-role client, so Row Level
 * Security is bypassed here — which is exactly why nothing in this file may be
 * imported by client code.
 */

/** Turns a Supabase error into a thrown Error with its message. */
function unwrap<T>(result: { data: T | null; error: { message: string } | null }, fallback: T): T {
  if (result.error) throw new Error(result.error.message);
  return (result.data ?? fallback) as T;
}

// -- catalog ---------------------------------------------------------------

export async function listMovies(): Promise<MovieRow[]> {
  const result = await adminClient()
    .from("velora_movies")
    .select("*")
    .order("created_at", { ascending: false });
  return unwrap<MovieRow[]>(result, []);
}

export async function listSeries(): Promise<SeriesRow[]> {
  const result = await adminClient()
    .from("velora_series")
    .select("*")
    .order("created_at", { ascending: false });
  return unwrap<SeriesRow[]>(result, []);
}

export async function getSeries(id: string): Promise<SeriesRow | null> {
  const result = await adminClient().from("velora_series").select("*").eq("id", id).maybeSingle();
  return unwrap<SeriesRow | null>(result, null);
}

export async function listEpisodes(seriesId: string): Promise<EpisodeRow[]> {
  const result = await adminClient()
    .from("velora_episodes")
    .select("*")
    .eq("series_id", seriesId)
    .order("season_number", { ascending: true })
    .order("episode_number", { ascending: true });
  return unwrap<EpisodeRow[]>(result, []);
}

export async function listCategories(): Promise<CategoryRow[]> {
  const result = await adminClient()
    .from("velora_categories")
    .select("*")
    .order("sort_order", { ascending: true });
  return unwrap<CategoryRow[]>(result, []);
}

export async function listBanners(): Promise<BannerRow[]> {
  const result = await adminClient()
    .from("velora_banners")
    .select("*")
    .order("sort_order", { ascending: true });
  return unwrap<BannerRow[]>(result, []);
}

export async function listNotifications(limit = 50): Promise<NotificationRow[]> {
  const result = await adminClient()
    .from("velora_notifications")
    .select("*")
    .order("created_at", { ascending: false })
    .limit(limit);
  return unwrap<NotificationRow[]>(result, []);
}

// -- users -----------------------------------------------------------------

/**
 * Lists Supabase Auth users together with their profiles. `auth.admin` is only
 * available with the service-role key, which is why this lives here and not in
 * the app.
 */
export async function listUsers(limit = 100): Promise<AdminUser[]> {
  const client = adminClient();
  const { data, error } = await client.auth.admin.listUsers({ page: 1, perPage: limit });
  if (error) throw new Error(error.message);

  const users = data?.users ?? [];
  const ids = users.map((user) => user.id);
  let profiles: ProfileRow[] = [];
  if (ids.length > 0) {
    const profileResult = await client.from("velora_profiles").select("*").in("user_id", ids);
    profiles = unwrap<ProfileRow[]>(profileResult, []);
  }

  return users.map((user) => ({
    id: user.id,
    email: user.email ?? null,
    phone: user.phone ?? null,
    created_at: user.created_at,
    last_sign_in_at: user.last_sign_in_at ?? null,
    email_confirmed_at: user.email_confirmed_at ?? null,
    profiles: profiles.filter((profile) => profile.user_id === user.id),
  }));
}

/** Deletes a user everywhere: Auth, rows and Storage files. */
export async function deleteUserCompletely(userId: string): Promise<void> {
  const client = adminClient();

  // Storage first — objects in avatars/<userId>/…
  const { data: avatarFiles } = await client.storage.from("velora_avatars").list(userId, { limit: 100 });
  if (avatarFiles && avatarFiles.length > 0) {
    await client.storage.from("velora_avatars").remove(avatarFiles.map((file) => `${userId}/${file.name}`));
  }

  // Postgres rows. Order matters only for readability; there are no cascades we
  // rely on here.
  await client.from("velora_my_list").delete().eq("user_id", userId);
  await client.from("velora_watch_history").delete().eq("user_id", userId);
  await client.from("velora_watch_progress").delete().eq("user_id", userId);
  await client.from("velora_user_preferences").delete().eq("user_id", userId);
  await client.from("velora_notifications").delete().eq("user_id", userId);
  await client.from("velora_profiles").delete().eq("user_id", userId);

  const { error } = await client.auth.admin.deleteUser(userId);
  if (error) throw new Error(error.message);
}

// -- analytics -------------------------------------------------------------

async function countRows(table: string, apply?: (query: any) => any): Promise<number> {
  let query = adminClient().from(table).select("*", { count: "exact", head: true });
  if (apply) query = apply(query);
  const { count, error } = await query;
  if (error) throw new Error(`${table}: ${error.message}`);
  return count ?? 0;
}

/** Everything the dashboard shows, gathered in one pass. */
export async function dashboardStats(): Promise<DashboardStats> {
  const client = adminClient();

  const [
    users,
    profiles,
    movies,
    publishedMovies,
    series,
    episodes,
    categories,
    banners,
    notifications,
    myListItems,
    watchHistory,
    activeWatchProgress,
  ] = await Promise.all([
    countUsers(),
    countRows("profiles"),
    countRows("movies"),
    countRows("movies", (query) => query.eq("is_published", true)),
    countRows("series"),
    countRows("episodes"),
    countRows("categories"),
    countRows("banners"),
    countRows("notifications"),
    countRows("my_list"),
    countRows("watch_history"),
    countRows("watch_progress"),
  ]);

  const recentUsers = (await listUsers(5)).slice(0, 5);

  // Most-watched titles, from watch_progress rows.
  const progressResult = await client
    .from("velora_watch_progress")
    .select("tmdb_id, media_type")
    .limit(1000);
  const rows = unwrap<Array<{ tmdb_id: number; media_type: string }>>(progressResult, []);
  const tally = new Map<string, { tmdb_id: number; media_type: string; viewers: number }>();
  for (const row of rows) {
    const key = `${row.media_type}-${row.tmdb_id}`;
    const existing = tally.get(key);
    if (existing) existing.viewers += 1;
    else tally.set(key, { tmdb_id: row.tmdb_id, media_type: row.media_type, viewers: 1 });
  }
  const topTitles = [...tally.values()].sort((a, b) => b.viewers - a.viewers).slice(0, 10);

  return {
    users,
    profiles,
    movies,
    publishedMovies,
    series,
    episodes,
    categories,
    banners,
    notifications,
    myListItems,
    watchHistory,
    activeWatchProgress,
    recentUsers,
    topTitles,
  };
}

async function countUsers(): Promise<number> {
  const { data, error } = await adminClient().auth.admin.listUsers({ page: 1, perPage: 1 });
  if (error) throw new Error(error.message);
  return (data as unknown as { total?: number })?.total ?? data?.users?.length ?? 0;
}
