import Link from "next/link";

export default function NotFound() {
  return (
    <div className="login-wrap">
      <div className="card login-card">
        <h1>Not found</h1>
        <p>That page does not exist in the VELORA admin panel.</p>
        <Link className="btn" href="/dashboard" style={{ marginTop: 12 }}>Back to the dashboard</Link>
      </div>
    </div>
  );
}
