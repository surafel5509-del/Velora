package com.velora.core.network.framextv

import com.velora.core.network.framextv.dto.FrameXtvDetailsDto
import com.velora.core.network.framextv.dto.FrameXtvHomeDto
import com.velora.core.network.framextv.dto.FrameXtvListDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * frameXTV public catalog API, proxied through the Supabase
 * `framextv-proxy` Edge Function. Fallback for catalog data.
 */
interface FrameXtvApiService {

    @GET("velora-framextv-proxy")
    suspend fun home(@Query("path") path: String = "/api/home"): FrameXtvHomeDto

    @GET("velora-framextv-proxy")
    suspend fun search(
        @Query("path") path: String,
        @Query("q") query: String,
    ): FrameXtvListDto

    @GET("velora-framextv-proxy")
    suspend fun details(@Query("path") path: String): FrameXtvDetailsDto

    @GET("velora-framextv-proxy")
    suspend fun season(@Query("path") path: String): FrameXtvListDto
}
