import { deleteMovie, toggleMoviePublished } from "./actions";
import { MovieForm } from "./movie-form";
import { listMovies } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Movie catalog management. */
export default async function MoviesPage() {
  const movies = await listMovies();

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Movies</h1>
          <p>{movies.length} in the catalog. Only published rows appear in the app.</p>
        </div>
      </div>

      <MovieForm />

      <div className="card">
        {movies.length === 0 ? (
          <div className="empty">
            No movies yet. Add one above — the app reads this table through the catalog proxy.
          </div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Title</th>
                <th>TMDB</th>
                <th>Year</th>
                <th>Stream</th>
                <th>Status</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {movies.map((movie) => (
                <tr key={movie.id}>
                  <td>
                    <strong>{movie.title}</strong>
                    {movie.genres && movie.genres.length > 0 ? (
                      <div className="muted" style={{ fontSize: 12 }}>{movie.genres.join(" · ")}</div>
                    ) : null}
                  </td>
                  <td className="muted">{movie.tmdb_id}</td>
                  <td className="muted">{movie.release_date ? movie.release_date.slice(0, 4) : "—"}</td>
                  <td>
                    {movie.stream_url ? (
                      <span className="pill ok">hosted</span>
                    ) : (
                      <span className="pill">frameXTV</span>
                    )}
                  </td>
                  <td>
                    {movie.is_published ? (
                      <span className="pill ok">published</span>
                    ) : (
                      <span className="pill off">draft</span>
                    )}
                  </td>
                  <td style={{ textAlign: "right", whiteSpace: "nowrap" }}>
                    <form action={toggleMoviePublished} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={movie.id} />
                      <input type="hidden" name="next" value={String(!movie.is_published)} />
                      <button className="secondary small" type="submit">
                        {movie.is_published ? "Unpublish" : "Publish"}
                      </button>
                    </form>{" "}
                    <form action={deleteMovie} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={movie.id} />
                      <button className="danger small" type="submit">Delete</button>
                    </form>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}
