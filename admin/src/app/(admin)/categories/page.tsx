import { deleteCategory } from "./actions";
import { CategoryForm } from "./category-form";
import { listCategories } from "@/lib/data";

export const dynamic = "force-dynamic";

/** Categories drive the genre rows on the Home screen. */
export default async function CategoriesPage() {
  const categories = await listCategories();

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Categories</h1>
          <p>{categories.length} categories. The app shows these as Home rows, in sort order.</p>
        </div>
      </div>

      <CategoryForm />

      <div className="card">
        {categories.length === 0 ? (
          <div className="empty">No categories yet.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Slug</th>
                <th>Description</th>
                <th>Order</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {categories.map((category) => (
                <tr key={category.id}>
                  <td><strong>{category.name}</strong></td>
                  <td className="muted"><code>{category.slug}</code></td>
                  <td className="muted">{category.description ?? "-"}</td>
                  <td className="muted">{category.sort_order}</td>
                  <td style={{ textAlign: "right" }}>
                    <form action={deleteCategory} style={{ display: "inline" }}>
                      <input type="hidden" name="id" value={category.id} />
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
