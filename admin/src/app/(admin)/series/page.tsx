import Link from "next/link";
import { deleteSeries } from "./actions";
import { SeriesForm } from "./series-form";
import { listSeries } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Series catalog, with a link through to each series' episodes. */
export default async function SeriesPage() {
  const series = await listSeries();

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Series</h1>
          <p>{series.length} in the catalog. Open a series to manage its episodes and subtitles.</p>
        </div>
      </div>

      <SeriesForm />

      <div className="card">
        {series.length === 0 ? (
          <div className="empty">No series yet. Add one above.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Title</th>
                <th>TMDB</th>
                <th>First aired</th>
                <th>Status</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {series.map((item) => (
                <tr key={item.id}>
                  <td>
                    <strong>{item.title}</strong>
                    {item.genres && item.genres.length > 0 ? (
                      <div className="muted" style={{ fontSize: 12 }}>{item.genres.join(" / ")}</div>
                    ) : null}
                  </td>
                  <td className="muted">{item.tmdb_id}</td>
                  <td className="muted">{item.first_air_date ? item.first_air_date.slice(0, 4) : "-"}</td>
                  <td>
                    {item.is_published ? (
                      <span className="pill ok">published</span>
                    ) : (
                      <span className="pill off">draft</span>
                    )}
                  </td>
                  <td style={{ textAlign: "right", whiteSpace: "nowrap" }}>
                    <Link className="btn secondary small" href={`/series/${item.id}`}>Episodes</Link>{" "}
                    <form action={deleteSeries} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={item.id} />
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
