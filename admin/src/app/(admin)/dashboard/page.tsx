import { StatCard } from "@/components/StatCard";
import { dashboardStats } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Analytics overview: users, catalog size and what is actually being watched. */
export default async function DashboardPage() {
  const stats = await dashboardStats();

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Dashboard</h1>
          <p>Live figures from your Supabase project.</p>
        </div>
      </div>

      <div className="grid stats">
        <StatCard label="Registered users" value={stats.users} />
        <StatCard label="Profiles" value={stats.profiles} />
        <StatCard label="Movies" value={stats.movies} hint={`${stats.publishedMovies} published`} />
        <StatCard label="Series" value={stats.series} hint={`${stats.episodes} episodes`} />
        <StatCard label="Categories" value={stats.categories} />
        <StatCard label="Banners" value={stats.banners} />
        <StatCard label="Notifications sent" value={stats.notifications} />
        <StatCard label="My List items" value={stats.myListItems} />
        <StatCard label="Watch history rows" value={stats.watchHistory} />
        <StatCard label="In progress" value={stats.activeWatchProgress} hint="resume positions" />
      </div>

      <div className="grid two" style={{ marginTop: 24 }}>
        <div className="card">
          <h2>Most watched</h2>
          {stats.topTitles.length === 0 ? (
            <div className="empty">Nobody has started watching anything yet.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Title</th>
                  <th>Type</th>
                  <th>Viewers</th>
                </tr>
              </thead>
              <tbody>
                {stats.topTitles.map((title) => (
                  <tr key={`${title.media_type}-${title.tmdb_id}`}>
                    <td className="muted">TMDB #{title.tmdb_id}</td>
                    <td>
                      <span className="pill accent">{title.media_type}</span>
                    </td>
                    <td>{title.viewers.toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <div className="card">
          <h2>Newest users</h2>
          {stats.recentUsers.length === 0 ? (
            <div className="empty">No accounts yet.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Email</th>
                  <th>Joined</th>
                </tr>
              </thead>
              <tbody>
                {stats.recentUsers.map((user) => (
                  <tr key={user.id}>
                    <td>{user.email ?? user.phone ?? <span className="muted">—</span>}</td>
                    <td className="muted">{new Date(user.created_at).toLocaleDateString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </>
  );
}
