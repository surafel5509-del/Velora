"use client";

import { useActionState, useState } from "react";
import type { BannerRow } from "@/lib/types";
import type { ActionResult } from "../movies/actions";
import { saveBanner } from "./actions";

/** Create / edit form for a Home hero banner. */
export function BannerForm({ banner }: { banner?: BannerRow }) {
  const [open, setOpen] = useState(Boolean(banner));
  const [state, formAction, pending] = useActionState<ActionResult | null, FormData>(
    saveBanner,
    null,
  );

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)}>
        + Add a banner
      </button>
    );
  }

  return (
    <div className="card" style={{ marginBottom: 16 }}>
      <h2>{banner ? `Edit ${banner.title}` : "New banner"}</h2>
      <form action={formAction}>
        {banner ? <input type="hidden" name="id" value={banner.id} /> : null}
        <div className="row">
          <div className="field">
            <label htmlFor="title">Title</label>
            <input id="title" name="title" required defaultValue={banner?.title ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="subtitle">Subtitle</label>
            <input id="subtitle" name="subtitle" defaultValue={banner?.subtitle ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="cta_label">Button label</label>
            <input id="cta_label" name="cta_label" placeholder="Watch now" defaultValue={banner?.cta_label ?? ""} />
          </div>
        </div>
        <div className="field">
          <label htmlFor="image_url">Image URL</label>
          <input id="image_url" name="image_url" required defaultValue={banner?.image_url ?? ""} />
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="target_media_id">Opens title (e.g. movie-603)</label>
            <input id="target_media_id" name="target_media_id" defaultValue={banner?.target_media_id ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="sort_order">Sort order</label>
            <input id="sort_order" name="sort_order" type="number" defaultValue={banner?.sort_order ?? 0} />
          </div>
        </div>
        <div className="row">
          <div className="field">
            <label htmlFor="starts_at">Starts at (optional)</label>
            <input id="starts_at" name="starts_at" type="datetime-local" defaultValue={banner?.starts_at?.slice(0, 16) ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="ends_at">Ends at (optional)</label>
            <input id="ends_at" name="ends_at" type="datetime-local" defaultValue={banner?.ends_at?.slice(0, 16) ?? ""} />
          </div>
        </div>
        <div className="field">
          <label style={{ display: "flex", alignItems: "center", gap: 8, textTransform: "none" }}>
            <input type="checkbox" name="is_active" defaultChecked={banner?.is_active ?? true} style={{ width: "auto" }} />
            Active (shown in the app)
          </label>
        </div>
        {state ? <div className={`notice ${state.ok ? "ok" : "error"}`}>{state.message}</div> : null}
        <div className="row" style={{ flex: "0 0 auto" }}>
          <button type="submit" disabled={pending}>
            {pending ? "Saving..." : banner ? "Save changes" : "Add banner"}
          </button>
          <button type="button" className="secondary" onClick={() => setOpen(false)}>Cancel</button>
        </div>
      </form>
    </div>
  );
}
