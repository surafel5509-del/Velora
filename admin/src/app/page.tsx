import { redirect } from "next/navigation";
import { currentAdmin } from "@/lib/auth";
import { isConfigured } from "@/lib/supabase/admin";

export const dynamic = "force-dynamic";

/** Sends visitors to the dashboard when signed in, otherwise to the login. */
export default async function IndexPage() {
  if (!isConfigured()) {
    redirect("/login?reason=unconfigured");
  }
  const admin = await currentAdmin();
  redirect(admin ? "/dashboard" : "/login");
}
