import { NextResponse } from "next/server";
import { adminClient, isConfigured, missingConfig } from "@/lib/supabase/admin";

export const dynamic = "force-dynamic";

/**
 * Liveness probe for the admin panel.
 *
 * Returns 200 with `configured: false` when the environment is incomplete, so a
 * deployment can be smoke-tested before Supabase is wired up. With
 * `ADMIN_HEALTH_TOKEN` set, `?token=…` also runs a real database round trip.
 */
export async function GET(request: Request) {
  const url = new URL(request.url);
  const token = url.searchParams.get("token");
  const expected = process.env.ADMIN_HEALTH_TOKEN;

  const body: Record<string, unknown> = {
    service: "velora-admin",
    status: "ok",
    configured: isConfigured(),
    missing: missingConfig(),
    time: new Date().toISOString(),
  };

  if (expected && token === expected && isConfigured()) {
    try {
      const { error } = await adminClient().from("velora_categories").select("id", { head: true, count: "exact" });
      body.database = error ? `error: ${error.message}` : "ok";
    } catch (error) {
      body.database = `error: ${error instanceof Error ? error.message : "unknown"}`;
    }
  }

  return NextResponse.json(body, { status: 200 });
}
