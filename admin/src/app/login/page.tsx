import { redirect } from "next/navigation";
import { ConfigNotice } from "@/components/ConfigNotice";
import { currentAdmin } from "@/lib/auth";
import { isConfigured } from "@/lib/supabase/admin";
import { LoginForm } from "./login-form";

export const dynamic = "force-dynamic";

export default async function LoginPage({
  searchParams,
}: {
  searchParams: Promise<{ reason?: string }>;
}) {
  if (isConfigured()) {
    const admin = await currentAdmin();
    if (admin) redirect("/dashboard");
  }
  const params = await searchParams;

  return (
    <div className="login-wrap">
      <div className="card login-card">
        <div className="brand" style={{ marginBottom: 20 }}>
          <div className="brand-mark">V</div>
          <div>
            <div className="brand-name">VELORA</div>
            <div className="brand-sub">ADMIN</div>
          </div>
        </div>
        <h1>Sign in</h1>
        <p>Use an account listed in <code>ADMIN_EMAILS</code>.</p>
        {params?.reason === "unconfigured" ? <ConfigNotice /> : null}
        {params?.reason === "denied" ? (
          <div className="notice error" style={{ marginTop: 12 }}>
            That account signed in, but it is not on the ADMIN_EMAILS list.
          </div>
        ) : null}
        <LoginForm />
        <div className="footer-note">
          The panel talks to Supabase with the service-role key, on the server only.
        </div>
      </div>
    </div>
  );
}
