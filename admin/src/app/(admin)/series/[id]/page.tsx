import Link from "next/link";
import { deleteEpisode } from "../actions";
import { EpisodeForm } from "./episode-form";
import { getSeries, listEpisodes } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Episodes of one series, including subtitle and skip-intro timings. */
export default async function SeriesEpisodesPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const { id } = await params;
  const series = await getSeries(id);
  const episodes = await listEpisodes(id);

  if (!series) {
    return (
      <div className="card">
        <h1>Series not found</h1>
        <p>It may have been deleted.</p>
        <Link className="btn secondary" href="/series">Back to series</Link>
      </div>
    );
  }

  return (
    <>
      <div className="page-head">
        <div>
          <h1>{series.title}</h1>
          <p>{episodes.length} episodes.</p>
        </div>
        <Link className="btn secondary" href="/series">Back to series</Link>
      </div>

      <EpisodeForm seriesId={series.id} />

      <div className="card">
        {episodes.length === 0 ? (
          <div className="empty">No episodes yet. Add the first one above.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Episode</th>
                <th>Title</th>
                <th>Stream</th>
                <th>Subtitles</th>
                <th>Intro skip</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {episodes.map((episode) => (
                <tr key={episode.id}>
                  <td className="muted">S{episode.season_number} E{episode.episode_number}</td>
                  <td><strong>{episode.title ?? "Untitled"}</strong></td>
                  <td>
                    {episode.stream_url ? (
                      <span className="pill ok">hosted</span>
                    ) : (
                      <span className="pill">frameXTV</span>
                    )}
                  </td>
                  <td>
                    {episode.subtitle_url ? (
                      <span className="pill ok">yes</span>
                    ) : (
                      <span className="pill">none</span>
                    )}
                  </td>
                  <td className="muted">
                    {episode.intro_start_seconds !== null && episode.intro_end_seconds !== null
                      ? `${episode.intro_start_seconds}s - ${episode.intro_end_seconds}s`
                      : "-"}
                  </td>
                  <td style={{ textAlign: "right" }}>
                    <form action={deleteEpisode} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={episode.id} />
                      <input type="hidden" name="series_id" value={series.id} />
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
