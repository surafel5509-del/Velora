package com.velora.core.data.settings

import com.velora.core.domain.repository.BackendStatusRepository
import com.velora.core.network.supabase.SupabaseConfig
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the build-time Supabase configuration (`local.properties` →
 * BuildConfig) and answers whether the backend is ready.
 */
@Singleton
class BackendStatusRepositoryImpl @Inject constructor(
    private val config: SupabaseConfig,
) : BackendStatusRepository {

    override fun isConfigured(): Boolean = config.isConfigured

    override fun oauthRedirectUrl(): String = config.redirectUrl
}
