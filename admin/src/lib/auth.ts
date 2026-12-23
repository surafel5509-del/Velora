import "server-only";

import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { adminClient, isConfigured } from "@/lib/supabase/admin";

/**
 * Admin authentication.
 *
 * Sign-in is a real Supabase Auth password grant (`POST /auth/v1/token`), and
 * the resulting access token is stored in an httpOnly cookie. Every request
 * re-verifies the token against Supabase and checks the email against the
 * `ADMIN_EMAILS` allow-list, so a valid end-user account is *not* enough to get
 * in — an account has to be explicitly listed.
 */

export const SESSION_COOKIE = "velora_admin_session";

export interface AdminIdentity {
  userId: string;
  email: string;
}

/** The allow-listed admin emails, lower-cased. */
export function allowedAdmins(): string[] {
  return (process.env.ADMIN_EMAILS ?? "")
    .split(",")
    .map((entry) => entry.trim().toLowerCase())
    .filter(Boolean);
}

/** True when [email] is allowed into this panel. */
export function isAdminEmail(email: string | null | undefined): boolean {
  if (!email) return false;
  return allowedAdmins().includes(email.toLowerCase());
}

/**
 * Exchanges an email and password for a Supabase session and returns the
 * access token, or throws with a readable message.
 */
export async function signInWithPassword(
  email: string,
  password: string,
): Promise<{ accessToken: string; refreshToken: string; expiresIn: number }> {
  const url = process.env.SUPABASE_URL;
  const anonKey = process.env.SUPABASE_ANON_KEY ?? process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!url || !anonKey) {
    throw new Error("SUPABASE_URL and SUPABASE_ANON_KEY must be set to sign in.");
  }

  const response = await fetch(`${url.replace(/\/$/, "")}/auth/v1/token?grant_type=password`, {
    method: "POST",
    headers: { "Content-Type": "application/json", apikey: anonKey },
    body: JSON.stringify({ email, password }),
    cache: "no-store",
  });

  const payload = (await response.json().catch(() => ({}))) as {
    access_token?: string;
    refresh_token?: string;
    expires_in?: number;
    error_description?: string;
    msg?: string;
    message?: string;
  };

  if (!response.ok || !payload.access_token) {
    throw new Error(
      payload.error_description ?? payload.msg ?? payload.message ?? "Sign-in failed.",
    );
  }

  return {
    accessToken: payload.access_token,
    refreshToken: payload.refresh_token ?? "",
    expiresIn: payload.expires_in ?? 3600,
  };
}

/**
 * Verifies a Supabase access token and returns the admin identity, or null
 * when the token is invalid or the account is not an admin.
 */
export async function identityForToken(accessToken: string): Promise<AdminIdentity | null> {
  if (!accessToken) return null;
  try {
    const { data, error } = await adminClient().auth.getUser(accessToken);
    if (error || !data?.user) return null;
    const email = data.user.email;
    if (!isAdminEmail(email)) return null;
    return { userId: data.user.id, email: email as string };
  } catch {
    return null;
  }
}

/** The signed-in admin for this request, or null. */
export async function currentAdmin(): Promise<AdminIdentity | null> {
  const store = await cookies();
  const token = store.get(SESSION_COOKIE)?.value;
  if (!token) return null;
  return identityForToken(token);
}

/**
 * Use at the top of every admin page or action: returns the admin, or sends
 * the visitor back to the login screen.
 */
export async function requireAdmin(): Promise<AdminIdentity> {
  if (!isConfigured()) {
    redirect("/login?reason=unconfigured");
  }
  const admin = await currentAdmin();
  if (!admin) {
    redirect("/login");
  }
  return admin;
}
