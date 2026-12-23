/**
 * Row shapes for the VELORA Postgres schema.
 *
 * Mirrors supabase/migrations/001_initial_schema.sql. Kept hand-written and
 * small on purpose: the admin panel only needs the columns it edits, and a
 * compile error here is cheaper than a surprise at runtime.
 */

export interface MovieRow {
  id: string;
  tmdb_id: number;
  title: string;
  overview: string | null;
  poster_path: string | null;
  backdrop_path: string | null;
  release_date: string | null;
  runtime_minutes: number | null;
  genres: string[] | null;
  rating: number | null;
  stream_url: string | null;
  trailer_key: string | null;
  is_published: boolean;
  created_at: string;
}

export interface SeriesRow {
  id: string;
  tmdb_id: number;
  title: string;
  overview: string | null;
  poster_path: string | null;
  backdrop_path: string | null;
  first_air_date: string | null;
  genres: string[] | null;
  rating: number | null;
  trailer_key: string | null;
  is_published: boolean;
  created_at: string;
}

export interface EpisodeRow {
  id: string;
  series_id: string;
  season_number: number;
  episode_number: number;
  title: string | null;
  overview: string | null;
  still_path: string | null;
  duration_minutes: number | null;
  air_date: string | null;
  stream_url: string | null;
  subtitle_url: string | null;
  intro_start_seconds: number | null;
  intro_end_seconds: number | null;
}

export interface CategoryRow {
  id: string;
  name: string;
  slug: string;
  description: string | null;
  sort_order: number;
}

export interface BannerRow {
  id: string;
  title: string;
  subtitle: string | null;
  image_url: string;
  target_media_id: string | null;
  cta_label: string | null;
  sort_order: number;
  is_active: boolean;
  starts_at: string | null;
  ends_at: string | null;
}

export interface ProfileRow {
  id: string;
  user_id: string;
  name: string;
  avatar_url: string | null;
  is_kids: boolean;
  created_at: string;
}

export interface NotificationRow {
  id: string;
  user_id: string | null;
  title: string;
  body: string | null;
  image_url: string | null;
  data: Record<string, string | null> | null;
  is_read: boolean;
  created_at: string;
}

export interface AdminUser {
  id: string;
  email: string | null;
  phone: string | null;
  created_at: string;
  last_sign_in_at: string | null;
  email_confirmed_at: string | null;
  profiles: ProfileRow[];
}

export interface DashboardStats {
  users: number;
  profiles: number;
  movies: number;
  publishedMovies: number;
  series: number;
  episodes: number;
  categories: number;
  banners: number;
  notifications: number;
  myListItems: number;
  watchHistory: number;
  activeWatchProgress: number;
  recentUsers: AdminUser[];
  topTitles: Array<{ tmdb_id: number; media_type: string; viewers: number }>;
}
