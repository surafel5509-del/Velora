/** A single number with a label, used across the dashboard. */
export function StatCard({ label, value, hint }: { label: string; value: number | string; hint?: string }) {
  return (
    <div className="card">
      <div className="stat-value">{typeof value === "number" ? value.toLocaleString() : value}</div>
      <div className="stat-label">{label}</div>
      {hint ? <div className="stat-label" style={{ marginTop: 4 }}>{hint}</div> : null}
    </div>
  );
}
