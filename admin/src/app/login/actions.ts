"use server";

import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import {
  SESSION_COOKIE,
  allowedAdmins,
  isAdminEmail,
  signInWithPassword,
} from "@/lib/auth";

export interface LoginState {
  error: string | null;
}

/**
 * Signs an admin in.
 *
 * The password grant happens on the server, the email is checked against the
 * `ADMIN_EMAILS` allow-list, and only then is the access token stored in an
 * httpOnly cookie.
 */
export async function loginAction(_prev: LoginState, formData: FormData): Promise<LoginState> {
  const email = String(formData.get("email") ?? "").trim();
  const password = String(formData.get("password") ?? "");

  if (!email || !password) {
    return { error: "Enter your email and password." };
  }
  if (allowedAdmins().length === 0) {
    return { error: "ADMIN_EMAILS is empty. Add your address to admin/.env.local first." };
  }
  if (!isAdminEmail(email)) {
    return { error: "That address is not on the ADMIN_EMAILS list." };
  }

  try {
    const session = await signInWithPassword(email, password);
    const store = await cookies();
    store.set(SESSION_COOKIE, session.accessToken, {
      httpOnly: true,
      sameSite: "lax",
      secure: process.env.NODE_ENV === "production",
      path: "/",
      maxAge: session.expiresIn,
    });
  } catch (error) {
    return { error: error instanceof Error ? error.message : "Sign-in failed." };
  }

  redirect("/dashboard");
}
