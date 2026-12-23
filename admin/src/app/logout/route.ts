import { NextResponse } from "next/server";
import { SESSION_COOKIE } from "@/lib/auth";

/** Clears the admin session cookie. */
export async function POST(request: Request) {
  const response = NextResponse.redirect(new URL("/login", request.url), { status: 303 });
  response.cookies.set(SESSION_COOKIE, "", { path: "/", maxAge: 0 });
  return response;
}

/** Also allowed as a link, for convenience. */
export async function GET(request: Request) {
  return POST(request);
}
