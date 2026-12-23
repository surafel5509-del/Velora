/** Inline status message. */
export function Notice({
  kind = "warn",
  children,
}: {
  kind?: "ok" | "error" | "warn";
  children: React.ReactNode;
}) {
  return <div className={`notice ${kind}`}>{children}</div>;
}
