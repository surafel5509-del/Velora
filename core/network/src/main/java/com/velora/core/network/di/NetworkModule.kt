package com.velora.core.network.di

import com.velora.core.network.BuildConfig
import com.velora.core.network.framextv.FrameXtvApiService
import com.velora.core.network.supabase.AccessTokenProvider
import com.velora.core.network.supabase.InMemoryAccessTokenProvider
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.auth.SupabaseAuthApi
import com.velora.core.network.supabase.functions.SupabaseFunctionsApi
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.tmdb.TmdbApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Qualifiers for the Supabase Retrofit instances. */
const val SUPABASE_AUTH = "supabaseAuth"
const val SUPABASE_REST = "supabaseRest"
const val SUPABASE_FUNCTIONS = "supabaseFunctions"
const val CATALOG_FUNCTIONS = "catalogFunctions"

/**
 * Network graph.
 *
 * Two kinds of traffic leave the app:
 *
 *  * **Supabase** — Auth (`/auth/v1`), Postgres (`/rest/v1`) and Edge
 *    Functions (`/functions/v1`). Every request carries the publishable anon
 *    key; when a user is signed in their JWT replaces it in the
 *    `Authorization` header so Row Level Security applies to the real user.
 *  * **Catalog proxies** — `tmdb-proxy` and `framextv-proxy` Edge Functions.
 *    The TMDB API key lives only in the function's environment, never in the
 *    APK.
 *
 * All base URLs come from `local.properties` through BuildConfig. Until those
 * values are filled in, [SupabaseConfig.isConfigured] is false and the app
 * shows its "connect your backend" screens instead of firing doomed requests.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideSupabaseConfig(): SupabaseConfig = SupabaseConfig.fromBuildConfig()

    @Provides
    @Singleton
    fun provideAccessTokenStore(): InMemoryAccessTokenProvider = InMemoryAccessTokenProvider()

    @Provides
    @Singleton
    fun provideAccessTokenProvider(store: InMemoryAccessTokenProvider): AccessTokenProvider = store

    /**
     * Attaches `apikey` to every call and, when signed in, the user's JWT as
     * the bearer token. Falls back to the anon key so unauthenticated calls
     * (sign-up, sign-in, public catalog) still work under RLS.
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(
        config: SupabaseConfig,
        tokenProvider: AccessTokenProvider,
    ): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor { chain ->
                val bearer = tokenProvider.accessToken()?.takeIf { it.isNotBlank() }
                    ?: config.anonKey
                val request = chain.request().newBuilder()
                    .header("apikey", config.anonKey)
                    .header("Authorization", "Bearer $bearer")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private fun buildRetrofit(
        baseUrl: String,
        client: OkHttpClient,
        json: Json,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    @Named(SUPABASE_AUTH)
    fun provideAuthRetrofit(
        config: SupabaseConfig,
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = buildRetrofit(config.authBaseUrl, okHttpClient, json)

    @Provides
    @Singleton
    @Named(SUPABASE_REST)
    fun provideRestRetrofit(
        config: SupabaseConfig,
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = buildRetrofit(config.restBaseUrl, okHttpClient, json)

    @Provides
    @Singleton
    @Named(SUPABASE_FUNCTIONS)
    fun provideFunctionsRetrofit(
        config: SupabaseConfig,
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = buildRetrofit(config.functionsBaseUrl, okHttpClient, json)

    @Provides
    @Singleton
    @Named(CATALOG_FUNCTIONS)
    fun provideCatalogRetrofit(
        config: SupabaseConfig,
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = buildRetrofit(config.functionsBaseUrl, okHttpClient, json)

    @Provides
    @Singleton
    fun provideSupabaseAuthApi(@Named(SUPABASE_AUTH) retrofit: Retrofit): SupabaseAuthApi =
        retrofit.create(SupabaseAuthApi::class.java)

    @Provides
    @Singleton
    fun provideSupabaseRestApi(@Named(SUPABASE_REST) retrofit: Retrofit): SupabaseRestApi =
        retrofit.create(SupabaseRestApi::class.java)

    @Provides
    @Singleton
    fun provideSupabaseFunctionsApi(
        @Named(SUPABASE_FUNCTIONS) retrofit: Retrofit,
    ): SupabaseFunctionsApi = retrofit.create(SupabaseFunctionsApi::class.java)

    @Provides
    @Singleton
    fun provideTmdbApiService(@Named(CATALOG_FUNCTIONS) retrofit: Retrofit): TmdbApiService =
        retrofit.create(TmdbApiService::class.java)

    @Provides
    @Singleton
    fun provideFrameXtvApiService(
        @Named(CATALOG_FUNCTIONS) retrofit: Retrofit,
    ): FrameXtvApiService = retrofit.create(FrameXtvApiService::class.java)
}
