import { deleteUser } from "./actions";
import { listUsers } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Registered accounts, their profiles, and a full delete. */
export default async function UsersPage() {
  const users = await listUsers(200);

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Users</h1>
          <p>{users.length} accounts. Deleting here removes Auth, rows and Storage files.</p>
        </div>
      </div>

      <div className="card">
        {users.length === 0 ? (
          <div className="empty">No accounts have signed up yet.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Email</th>
                <th>Profiles</th>
                <th>Confirmed</th>
                <th>Last seen</th>
                <th>Joined</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {users.map((user) => (
                <tr key={user.id}>
                  <td>
                    <strong>{user.email ?? user.phone ?? "no contact"}</strong>
                    <div className="muted" style={{ fontSize: 12 }}><code>{user.id}</code></div>
                  </td>
                  <td>
                    {user.profiles.length === 0 ? (
                      <span className="muted">none</span>
                    ) : (
                      user.profiles.map((profile) => (
                        <span key={profile.id} className={`pill ${profile.is_kids ? "accent" : ""}`} style={{ marginRight: 4 }}>
                          {profile.name}{profile.is_kids ? " (kids)" : ""}
                        </span>
                      ))
                    )}
                  </td>
                  <td>
                    {user.email_confirmed_at ? (
                      <span className="pill ok">yes</span>
                    ) : (
                      <span className="pill off">pending</span>
                    )}
                  </td>
                  <td className="muted">
                    {user.last_sign_in_at ? new Date(user.last_sign_in_at).toLocaleDateString() : "never"}
                  </td>
                  <td className="muted">{new Date(user.created_at).toLocaleDateString()}</td>
                  <td style={{ textAlign: "right" }}>
                    <form action={deleteUser} style={{ display: "inline" }}>
                      <input type="hidden" name="user_id" value={user.id} />
                      <button className="danger small" type="submit">Delete</button>
                    </form>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="notice warn" style={{ marginTop: 16 }}>
        Deleting an account is permanent. It removes the Auth user, their profiles, My List,
        watch history, resume positions, preferences, notifications and avatar files.
      </div>
    </>
  );
}
