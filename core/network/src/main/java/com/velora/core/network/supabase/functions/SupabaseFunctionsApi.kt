package com.velora.core.network.supabase.functions

import com.velora.core.network.supabase.rest.dto.DeleteAccountRequest
import com.velora.core.network.supabase.rest.dto.DeleteAccountResponse
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Supabase Edge Functions (`{url}/functions/v1/…`).
 *
 * `delete-account` is the mandatory, complete account deletion: the function
 * runs with the service-role key on the server and deletes the user's Storage
 * files, their rows in `profiles`, `my_list`, `watch_history`, `watch_progress`
 * and `user_preferences`, and finally the Auth user itself. The app can never
 * do that directly — by design.
 */
interface SupabaseFunctionsApi {

    @Headers("Content-Type: application/json")
    @POST("velora-delete-account")
    suspend fun deleteAccount(@Body body: DeleteAccountRequest): DeleteAccountResponse
}
