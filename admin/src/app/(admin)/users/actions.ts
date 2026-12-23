"use server";

import { revalidatePath } from "next/cache";
import { deleteUserCompletely } from "@/lib/data";

/**
 * Deletes a user everywhere: Storage objects, every Postgres table that holds
 * their rows, and finally the Auth account itself. This mirrors what the app's
 * own "Delete account" flow does through the delete-account Edge Function.
 */
export async function deleteUser(formData: FormData): Promise<void> {
  const userId = String(formData.get("user_id") ?? "").trim();
  if (!userId) return;
  await deleteUserCompletely(userId);
  revalidatePath("/users");
}
