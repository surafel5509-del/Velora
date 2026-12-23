"use client";

/** Shown when a page throws — most often a Supabase error or missing config. */
export default function GlobalError({ error, reset }: { error: Error; reset: () => void }) {
  return (
    <div className="login-wrap">
      <div className="card login-card">
        <h1>Something went wrong</h1>
        <p>{error.message}</p>
        <button onClick={reset} style={{ marginTop: 12 }}>Try again</button>
      </div>
    </div>
  );
}
