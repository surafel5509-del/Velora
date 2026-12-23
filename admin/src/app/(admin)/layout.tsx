import { ConfigNotice } from "@/components/ConfigNotice";
import { NavLinks } from "@/components/NavLinks";
import { SignOutButton } from "@/components/SignOutButton";
import { requireAdmin } from "@/lib/auth";

export const dynamic = "force-dynamic";

/**
 * Shell for every admin page.
 *
 * `requireAdmin()` runs first, so nothing below is reachable without a valid
 * session whose email is on the ADMIN_EMAILS list.
 */
export default async function AdminLayout({ children }: { children: React.ReactNode }) {
  const admin = await requireAdmin();

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">V</div>
          <div>
            <div className="brand-name">VELORA</div>
            <div className="brand-sub">ADMIN</div>
          </div>
        </div>
        <NavLinks />
        <div className="footer-note" style={{ marginTop: 28 }}>
          Signed in as
          <br />
          <strong style={{ color: "var(--text)" }}>{admin.email}</strong>
        </div>
        <SignOutButton />
      </aside>
      <main className="main">
        <ConfigNotice />
        {children}
      </main>
    </div>
  );
}
