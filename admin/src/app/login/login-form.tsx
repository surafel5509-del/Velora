"use client";

import { useActionState } from "react";
import { loginAction, type LoginState } from "./actions";

const initialState: LoginState = { error: null };

/** Email + password sign-in, backed by a server action. */
export function LoginForm() {
  const [state, formAction, pending] = useActionState(loginAction, initialState);

  return (
    <form action={formAction} style={{ marginTop: 16 }}>
      <div className="field">
        <label htmlFor="email">Email</label>
        <input id="email" name="email" type="email" autoComplete="email" required placeholder="you@example.com" />
      </div>
      <div className="field">
        <label htmlFor="password">Password</label>
        <input id="password" name="password" type="password" autoComplete="current-password" required />
      </div>
      {state.error ? <div className="notice error">{state.error}</div> : null}
      <button type="submit" disabled={pending} style={{ width: "100%", marginTop: 8 }}>
        {pending ? "Signing in…" : "Sign in"}
      </button>
    </form>
  );
}
