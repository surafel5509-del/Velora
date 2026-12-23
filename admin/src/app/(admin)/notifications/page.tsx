import { deleteNotification } from "./actions";
import { NotificationForm } from "./notification-form";
import { listNotifications } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Notification history plus the broadcast composer. */
export default async function NotificationsPage() {
  const notifications = await listNotifications(50);

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Notifications</h1>
          <p>Rows in the notifications table. The app shows a user their own rows plus broadcasts.</p>
        </div>
      </div>

      <NotificationForm />

      <div className="card">
        {notifications.length === 0 ? (
          <div className="empty">Nothing has been sent yet.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Title</th>
                <th>Audience</th>
                <th>Opens</th>
                <th>Sent</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {notifications.map((item) => (
                <tr key={item.id}>
                  <td>
                    <strong>{item.title}</strong>
                    {item.body ? <div className="muted" style={{ fontSize: 12 }}>{item.body}</div> : null}
                  </td>
                  <td>
                    {item.user_id ? (
                      <span className="pill">one user</span>
                    ) : (
                      <span className="pill accent">everyone</span>
                    )}
                  </td>
                  <td className="muted">
                    {item.data && item.data.target ? String(item.data.target) : "-"}
                    {item.data && item.data.media_id ? ` (${item.data.media_id})` : ""}
                  </td>
                  <td className="muted">{new Date(item.created_at).toLocaleString()}</td>
                  <td style={{ textAlign: "right" }}>
                    <form action={deleteNotification} style={{ display: "inline" }}>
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
