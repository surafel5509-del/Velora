import { deleteBanner, toggleBannerActive } from "./actions";
import { BannerForm } from "./banner-form";
import { listBanners } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Home hero banners. */
export default async function BannersPage() {
  const banners = await listBanners();

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Banners</h1>
          <p>{banners.length} banners. Active banners appear in the Home hero carousel.</p>
        </div>
      </div>

      <BannerForm />

      <div className="card">
        {banners.length === 0 ? (
          <div className="empty">No banners yet.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Title</th>
                <th>Opens</th>
                <th>Window</th>
                <th>Order</th>
                <th>Status</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {banners.map((banner) => (
                <tr key={banner.id}>
                  <td>
                    <strong>{banner.title}</strong>
                    {banner.subtitle ? <div className="muted" style={{ fontSize: 12 }}>{banner.subtitle}</div> : null}
                  </td>
                  <td className="muted">{banner.target_media_id ?? "-"}</td>
                  <td className="muted">
                    {banner.starts_at || banner.ends_at
                      ? `${banner.starts_at ? banner.starts_at.slice(0, 10) : "now"} - ${banner.ends_at ? banner.ends_at.slice(0, 10) : "open"}`
                      : "always"}
                  </td>
                  <td className="muted">{banner.sort_order}</td>
                  <td>
                    {banner.is_active ? (
                      <span className="pill ok">active</span>
                    ) : (
                      <span className="pill off">hidden</span>
                    )}
                  </td>
                  <td style={{ textAlign: "right", whiteSpace: "nowrap" }}>
                    <form action={toggleBannerActive} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={banner.id} />
                      <input type="hidden" name="next" value={String(!banner.is_active)} />
                      <button className="secondary small" type="submit">
                        {banner.is_active ? "Hide" : "Show"}
                      </button>
                    </form>{" "}
                    <form action={deleteBanner} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={banner.id} />
                      <button className="danger small" type="submit">Delete</button>
                    </form>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}
