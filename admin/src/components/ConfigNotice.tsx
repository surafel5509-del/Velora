import { missingConfig } from "@/lib/supabase/admin";

/** Explains exactly which environment variables are still missing. */
export function ConfigNotice() {
  const missing = missingConfig();
  if (missing.length === 0) return null;
  return (
    <div className="notice warn">
      <strong>This panel is not configured yet.</strong>
      <p style={{ margin: "6px 0 0" }}>
        Missing: {missing.map((name) => <code key={name}>{name}</code>).reduce(
          (acc, item, index) => (index === 0 ? [item] : [...acc, ", ", item]),
          [] as React.ReactNode[],
        )}
      </p>
      <p style={{ margin: "6px 0 0" }}>
        Copy <code>admin/.env.example</code> to <code>admin/.env.local</code>, fill in your Supabase
        project values and restart the panel.
      </p>
    </div>
  );
}
