"use client";

import { useActionState, useState } from "react";
import type { MovieRow } from "@/lib/types";
import { saveMovie, type ActionResult } from "./actions";

/** Create / edit form for a movie. */
export function MovieForm({ movie, onDone }: { movie?: MovieRow; onDone?: () => void }) {
  const [open, setOpen] = useState(Boolean(movie));
  const [state, formAction, pending] = useActionState<ActionResult | null, FormData>(
    saveMovie,
    null,
  );

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)}>
        + Add a movie
      </button>
    );
  }

  return (
    <div className="card" style={{ marginBottom: 16 }}>
      <h2>{movie ? `Edit “${movie.title}”` : "New movie"}</h2>
      <form action={formAction}>
        {movie ? <input type="hidden" name="id" value={movie.id} /> : null}
        <div className="row">
          <div className="field">
            <label htmlFor="tmdb_id">TMDB id</label>
            <input id="tmdb_id" name="tmdb_id" type="number" required defaultValue={movie?.tmdb_id ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="title">Title</label>
            <input id="title" name="title" required defaultValue={movie?.title ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="release_date">Release date</label>
            <input id="release_date" name="release_date" type="date" defaultValue={movie?.release_date ?? ""} />
          </div>
        </div>
        <div className="field">
          <label htmlFor="overview">Overview</label>
          <textarea id="overview" name="overview" rows={3} defaultValue={movie?.overview ?? ""} />
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="poster_path">Poster URL or path</label>
            <input id="poster_path" name="poster_path" defaultValue={movie?.poster_path ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="backdrop_path">Backdrop URL or path</label>
            <input id="backdrop_path" name="backdrop_path" defaultValue={movie?.backdrop_path ?? ""} />
          </div>
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="runtime_minutes">Runtime (minutes)</label>
            <input id="runtime_minutes" name="runtime_minutes" type="number" defaultValue={movie?.runtime_minutes ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="rating">Rating (0–10)</label>
            <input id="rating" name="rating" type="number" step="0.1" min="0" max="10" defaultValue={movie?.rating ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="genres">Genres (comma separated)</label>
            <input id="genres" name="genres" defaultValue={movie?.genres?.join(", ") ?? ""} />
          </div>
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="stream_url">Stream URL (your own, licensed content)</label>
            <input id="stream_url" name="stream_url" defaultValue={movie?.stream_url ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="trailer_key">YouTube trailer key</label>
            <input id="trailer_key" name="trailer_key" defaultValue={movie?.trailer_key ?? ""} />
          </div>
        </div>
        <div className="field">
          <label style={{ display: "flex", alignItems: "center", gap: 8, textTransform: "none" }}>
            <input
              type="checkbox"
              name="is_published"
              defaultChecked={movie?.is_published ?? true}
              style={{ width: "auto" }}
            />
            Published (visible in the app)
          </label>
        </div>
        {state ? <div className={`notice ${state.ok ? "ok" : "error"}`}>{state.message}</div> : null}
        <div className="row" style={{ flex: "0 0 auto" }}>
          <button type="submit" disabled={pending}>
            {pending ? "Saving…" : movie ? "Save changes" : "Add movie"}
          </button>
          <button
            type="button"
            className="secondary"
            onClick={() => {
              setOpen(false);
              onDone?.();
            }}
          >
            Cancel
          </button>
        </div>
      </form>
    </div>
  );
}
