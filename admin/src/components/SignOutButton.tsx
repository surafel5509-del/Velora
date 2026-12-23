/** Signs the admin out (clears the session cookie). */
export function SignOutButton() {
  return (
    <form action="/logout" method="post" style={{ marginTop: 24 }}>
      <button type="submit" className="secondary" style={{ width: "100%" }}>
        Sign out
      </button>
    </form>
  );
}
