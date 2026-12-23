"use client";

import { useActionState, useState } from "react";
import type { EpisodeRow } from "@/lib/types";
import type { ActionResult } from "../../movies/actions";
import { saveEpisode } from "../actions";

/** Create / edit form for one episode, including subtitle and skip-intro data. */
export function EpisodeForm({ seriesId, episode }: { seriesId: string; episode?: EpisodeRow }) {
  const [open, setOpen] = useState(Boolean(episode));
  const [state, formAction, pending] = useActionState<ActionResult | null, FormData>(
    saveEpisode,
    null,
  );

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)}>
        + Add an episode
      </button>
    );
  }

  return (
    <div className="card" style={{ marginBottom: 16 }}>
      <h2>{episode ? `Edit S${episode.season_number} E${episode.episode_number}` : "New episode"}</h2>
      <form action={formAction}>
        <input type="hidden" name="series_id" value={seriesId} />
        {episode ? <input type="hidden" name="id" value={episode.id} /> : null}
        <div className="row">
          <div className="field">
            <label htmlFor="season_number">Season</label>
            <input id="season_number" name="season_number" type="number" min="0" required defaultValue={episode?.season_number ?? 1} />
          </div>
          <div className="field">
            <label htmlFor="episode_number">Episode</label>
            <input id="episode_number" name="episode_number" type="number" min="1" required defaultValue={episode?.episode_number ?? 1} />
          </div>
          <div className="field">
            <label htmlFor="title">Title</label>
            <input id="title" name="title" defaultValue={episode?.title ?? ""} />
          </div>
        </div>
        <div className="field">
          <label htmlFor="overview">Overview</label>
          <textarea id="overview" name="overview" rows={2} defaultValue={episode?.overview ?? ""} />
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="still_path">Still URL or path</label>
            <input id="still_path" name="still_path" defaultValue={episode?.still_path ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="duration_minutes">Duration (minutes)</label>
            <input id="duration_minutes" name="duration_minutes" type="number" defaultValue={episode?.duration_minutes ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="air_date">Air date</label>
            <input id="air_date" name="air_date" type="date" defaultValue={episode?.air_date ?? ""} />
          </div>
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="stream_url">Stream URL (HLS or MP4 you host)</label>
            <input id="stream_url" name="stream_url" defaultValue={episode?.stream_url ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="subtitle_url">Subtitle URL (WebVTT)</label>
            <input id="subtitle_url" name="subtitle_url" defaultValue={episode?.subtitle_url ?? ""} />
          </div>
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="intro_start_seconds">Intro starts (seconds)</label>
            <input id="intro_start_seconds" name="intro_start_seconds" type="number" defaultValue={episode?.intro_start_seconds ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="intro_end_seconds">Intro ends (seconds)</label>
            <input id="intro_end_seconds" name="intro_end_seconds" type="number" defaultValue={episode?.intro_end_seconds ?? ""} />
          </div>
        </div>
        {state ? <div className={`notice ${state.ok ? "ok" : "error"}`}>{state.message}</div> : null}
        <div className="row" style={{ flex: "0 0 auto" }}>
          <button type="submit" disabled={pending}>
            {pending ? "Saving..." : episode ? "Save changes" : "Add episode"}
          </button>
          <button type="button" className="secondary" onClick={() => setOpen(false)}>Cancel</button>
        </div>
      </form>
    </div>
  );
}
