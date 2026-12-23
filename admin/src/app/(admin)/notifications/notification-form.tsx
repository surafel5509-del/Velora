"use client";

import { useActionState } from "react";
import type { ActionResult } from "../movies/actions";
import { sendNotification } from "./actions";

/** Composer for a broadcast or single-user notification. */
export function NotificationForm() {
  const [state, formAction, pending] = useActionState<ActionResult | null, FormData>(
    sendNotification,
    null,
  );

  return (
    <div className="card" style={{ marginBottom: 16 }}>
      <h2>Send a notification</h2>
      <form action={formAction}>
        <div className="row">
          <div className="field">
            <label htmlFor="title">Title</label>
            <input id="title" name="title" required placeholder="New this week" />
          </div>
          <div className="field">
            <label htmlFor="user_id">User id (blank = everyone)</label>
            <input id="user_id" name="user_id" placeholder="broadcast" />
          </div>
        </div>
        <div className="field">
          <label htmlFor="body">Message</label>
          <textarea id="body" name="body" rows={2} placeholder="Three new titles are now streaming." />
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="image_url">Image URL (optional)</label>
            <input id="image_url" name="image_url" />
          </div>
          <div className="field">
            <label htmlFor="target">Opens</label>
            <select id="target" name="target" defaultValue="">
              <option value="">Nothing</option>
              <option value="movie">A movie</option>
              <option value="series">A series</option>
              <option value="home">Home</option>
              <option value="my_list">My List</option>
              <option value="downloads">Downloads</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="media_id">Title id (for movie / series)</label>
            <input id="media_id" name="media_id" placeholder="movie-603" />
          </div>
        </div>
        {state ? <div className={`notice ${state.ok ? "ok" : "error"}`}>{state.message}</div> : null}
        <button type="submit" disabled={pending}>
          {pending ? "Sending..." : "Send"}
        </button>
      </form>
    </div>
  );
}
