"use client";

import { useActionState, useState } from "react";
import type { SeriesRow } from "@/lib/types";
import type { ActionResult } from "../movies/actions";
import { saveSeries } from "./actions";

/** Create / edit form for a series. */
export function SeriesForm({ series }: { series?: SeriesRow }) {
  const [open, setOpen] = useState(Boolean(series));
  const [state, formAction, pending] = useActionState<ActionResult | null, FormData>(
    saveSeries,
    null,
  );

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)}>
        + Add a series
      </button>
    );
  }

  return (
    <div className="card" style={{ marginBottom: 16 }}>
      <h2>{series ? `Edit ${series.title}` : "New series"}</h2>
      <form action={formAction}>
        {series ? <input type="hidden" name="id" value={series.id} /> : null}
        <div className="row">
          <div className="field">
            <label htmlFor="tmdb_id">TMDB id</label>
            <input id="tmdb_id" name="tmdb_id" type="number" required defaultValue={series?.tmdb_id ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="title">Title</label>
            <input id="title" name="title" required defaultValue={series?.title ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="first_air_date">First air date</label>
            <input id="first_air_date" name="first_air_date" type="date" defaultValue={series?.first_air_date ?? ""} />
          </div>
        </div>
        <div className="field">
          <label htmlFor="overview">Overview</label>
          <textarea id="overview" name="overview" rows={3} defaultValue={series?.overview ?? ""} />
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="poster_path">Poster URL or path</label>
            <input id="poster_path" name="poster_path" defaultValue={series?.poster_path ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="backdrop_path">Backdrop URL or path</label>
            <input id="backdrop_path" name="backdrop_path" defaultValue={series?.backdrop_path ?? ""} />
          </div>
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="rating">Rating (0-10)</label>
            <input id="rating" name="rating" type="number" step="0.1" min="0" max="10" defaultValue={series?.rating ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="genres">Genres (comma separated)</label>
            <input id="genres" name="genres" defaultValue={series?.genres?.join(", ") ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="trailer_key">YouTube trailer key</label>
            <input id="trailer_key" name="trailer_key" defaultValue={series?.trailer_key ?? ""} />
          </div>
        </div>
        <div className="field">
          <label style={{ display: "flex", alignItems: "center", gap: 8, textTransform: "none" }}>
            <input type="checkbox" name="is_published" defaultChecked={series?.is_published ?? true} style={{ width: "auto" }} />
            Published (visible in the app)
          </label>
        </div>
        {state ? <div className={`notice ${state.ok ? "ok" : "error"}`}>{state.message}</div> : null}
        <div className="row" style={{ flex: "0 0 auto" }}>
          <button type="submit" disabled={pending}>
            {pending ? "Saving..." : series ? "Save changes" : "Add series"}
          </button>
          <button type="button" className="secondary" onClick={() => setOpen(false)}>Cancel</button>
        </div>
      </form>
    </div>
  );
}
