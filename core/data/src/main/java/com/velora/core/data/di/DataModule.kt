package com.velora.core.data.di

import com.velora.core.data.auth.AuthRepositoryImpl
import com.velora.core.data.datasource.CatalogDataSource
import com.velora.core.data.datasource.SupabaseCatalogDataSource
import com.velora.core.data.downloads.DownloadRepositoryImpl
import com.velora.core.data.history.SearchHistoryRepositoryImpl
import com.velora.core.data.history.WatchHistoryRepositoryImpl
import com.velora.core.data.mylist.MyListRepositoryImpl
import com.velora.core.data.notifications.NotificationRepositoryImpl
import com.velora.core.data.profile.ProfileRepositoryImpl
import com.velora.core.data.progress.PlaybackProgressRepositoryImpl
import com.velora.core.data.realtime.RealtimeSyncImpl
import com.velora.core.data.repository.MediaRepositoryImpl
import com.velora.core.data.settings.BackendStatusRepositoryImpl
import com.velora.core.data.settings.UserPreferencesRepositoryImpl
import com.velora.core.domain.repository.AuthRepository
import com.velora.core.domain.repository.BackendStatusRepository
import com.velora.core.domain.repository.DownloadRepository
import com.velora.core.domain.repository.MediaRepository
import com.velora.core.domain.repository.MyListRepository
import com.velora.core.domain.repository.NotificationRepository
import com.velora.core.domain.repository.PlaybackProgressRepository
import com.velora.core.domain.repository.ProfileRepository
import com.velora.core.domain.repository.RealtimeSync
import com.velora.core.domain.repository.SearchHistoryRepository
import com.velora.core.domain.repository.UserPreferencesRepository
import com.velora.core.domain.repository.WatchHistoryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Binds every domain repository to its implementation.
 *
 * There is no mock or demo implementation any more: the catalog comes from
 * Supabase, and when the project is not configured the repositories return a
 * `backend_not_configured` result instead of invented content.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindCatalogDataSource(impl: SupabaseCatalogDataSource): CatalogDataSource

    @Binds
    @Singleton
    abstract fun bindMediaRepository(impl: MediaRepositoryImpl): MediaRepository

    @Binds
    @Singleton
    abstract fun bindMyListRepository(impl: MyListRepositoryImpl): MyListRepository

    @Binds
    @Singleton
    abstract fun bindSearchHistoryRepository(
        impl: SearchHistoryRepositoryImpl,
    ): SearchHistoryRepository

    @Binds
    @Singleton
    abstract fun bindPlaybackProgressRepository(
        impl: PlaybackProgressRepositoryImpl,
    ): PlaybackProgressRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: UserPreferencesRepositoryImpl,
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindBackendStatusRepository(
        impl: BackendStatusRepositoryImpl,
    ): BackendStatusRepository

    @Binds
    @Singleton
    abstract fun bindDownloadRepository(impl: DownloadRepositoryImpl): DownloadRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(
        impl: NotificationRepositoryImpl,
    ): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindWatchHistoryRepository(
        impl: WatchHistoryRepositoryImpl,
    ): WatchHistoryRepository

    @Binds
    @Singleton
    abstract fun bindRealtimeSync(impl: RealtimeSyncImpl): RealtimeSync
}
