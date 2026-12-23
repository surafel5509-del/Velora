import "server-only";

import { createClient, type SupabaseClient } from "@supabase/supabase-js";

/**
 * The Supabase service-role client.
 *
 * `import "server-only"` makes it a build error to import this file from a
 * client component, which is the mechanism that keeps the service-role key out
 * of the browser bundle. Everything that reads or writes in this panel goes
 * through here, on the server, after the admin guard has run.
 *
 * The client is created lazily so `next build` never needs real credentials:
 * the error is raised on the first actual query instead.
 */

let cached: SupabaseClient | null = null;

export class MissingConfigError extends Error {
  constructor(missing: string[]) {
    super(
      `VELORA admin is not configured. Set ${missing.join(", ")} in .env.local ` +
        `(see admin/.env.example) and restart.`,
    );
    this.name = "MissingConfigError";
  }
}

function requireEnv(name: string): string {
  const value = process.env[name];
  if (!value || value.trim() === "") {
    throw new MissingConfigError([name]);
  }
  return value.trim();
}

/** True when the panel has the environment it needs to reach Supabase. */
export function isConfigured(): boolean {
  return Boolean(process.env.SUPABASE_URL && process.env.SUPABASE_SERVICE_ROLE_KEY);
}

/** Which environment variables are still missing. */
export function missingConfig(): string[] {
  const missing: string[] = [];
  if (!process.env.SUPABASE_URL) missing.push("SUPABASE_URL");
  if (!process.env.SUPABASE_SERVICE_ROLE_KEY) missing.push("SUPABASE_SERVICE_ROLE_KEY");
  if (!process.env.ADMIN_EMAILS) missing.push("ADMIN_EMAILS");
  return missing;
}

/** The service-role client, created once per server process. */
export function adminClient(): SupabaseClient {
  if (cached) return cached;
  const url = requireEnv("SUPABASE_URL");
  const key = requireEnv("SUPABASE_SERVICE_ROLE_KEY");
  cached = createClient(url, key, {
    auth: {
      // The service-role client is not a signed-in user and must never persist
      // or refresh a session.
      autoRefreshToken: false,
      persistSession: false,
    },
    global: { headers: { "X-Client-Info": "velora-admin/1.0.0" } },
  });
  return cached;
}
