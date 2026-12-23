"use client";

import { useActionState, useState } from "react";
import type { CategoryRow } from "@/lib/types";
import type { ActionResult } from "../movies/actions";
import { saveCategory } from "./actions";

/** Create / edit form for a category (the genre rows on Home). */
export function CategoryForm({ category }: { category?: CategoryRow }) {
  const [open, setOpen] = useState(Boolean(category));
  const [state, formAction, pending] = useActionState<ActionResult | null, FormData>(
    saveCategory,
    null,
  );

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)}>
        + Add a category
      </button>
    );
  }

  return (
    <div className="card" style={{ marginBottom: 16 }}>
      <h2>{category ? `Edit ${category.name}` : "New category"}</h2>
      <form action={formAction}>
        {category ? <input type="hidden" name="id" value={category.id} /> : null}
        <div className="row">
          <div className="field">
            <label htmlFor="name">Name</label>
            <input id="name" name="name" required defaultValue={category?.name ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="slug">Slug (optional)</label>
            <input id="slug" name="slug" placeholder="left blank to derive from the name" defaultValue={category?.slug ?? ""} />
          </div>
          <div className="field">
            <label htmlFor="sort_order">Sort order</label>
            <input id="sort_order" name="sort_order" type="number" defaultValue={category?.sort_order ?? 0} />
          </div>
        </div>
        <div className="field">
          <label htmlFor="description">Description</label>
          <input id="description" name="description" defaultValue={category?.description ?? ""} />
        </div>
        {state ? <div className={`notice ${state.ok ? "ok" : "error"}`}>{state.message}</div> : null}
        <div className="row" style={{ flex: "0 0 auto" }}>
          <button type="submit" disabled={pending}>
            {pending ? "Saving..." : category ? "Save changes" : "Add category"}
          </button>
          <button type="button" className="secondary" onClick={() => setOpen(false)}>Cancel</button>
        </div>
      </form>
    </div>
  );
}
