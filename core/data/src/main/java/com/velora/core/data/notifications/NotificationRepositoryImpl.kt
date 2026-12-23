package com.velora.core.data.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraResult
import com.velora.core.data.auth.SessionManager
import com.velora.core.data.remote.SafeCall
import com.velora.core.domain.model.NotificationItem
import com.velora.core.domain.model.NotificationTarget
import com.velora.core.domain.repository.NotificationRepository
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.supabase.rest.dto.NotificationRowDto
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.notificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_notifications",
)

private const val MAX_NOTIFICATIONS = 100

/** Device cache of one notification. */
@Serializable
data class StoredNotification(
    val id: String,
    val title: String,
    val body: String? = null,
    val imageUrl: String? = null,
    val isRead: Boolean = false,
    val createdAtMillis: Long = 0L,
    val target: String = NotificationTarget.NOTHING.name,
    val mediaId: String? = null,
)

/**
 * [NotificationRepository] backed by the Supabase `notifications` table.
 *
 * The list is cached on the device, so the bell and the screen work offline;
 * [refresh] pulls the account's own rows plus broadcasts (rows with a null
 * `user_id`) and merges them in. Marking something read is optimistic locally
 * and pushed to the server, where RLS only allows a user to touch their own
 * rows — broadcasts are marked read on the device only.
 */
@Singleton
class NotificationRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val restApi: SupabaseRestApi,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val json: Json,
) : NotificationRepository {

    private val key = stringPreferencesKey("notifications")

    override fun observeNotifications(): Flow<List<NotificationItem>> =
        context.notificationDataStore.data.map { prefs ->
            decode(prefs[key])
                .map { it.toDomain() }
                .sortedByDescending { it.createdAtMillis }
        }

    override fun observeUnreadCount(): Flow<Int> =
        observeNotifications().map { list -> list.count { !it.isRead } }

    override suspend fun refresh(): VeloraResult<List<NotificationItem>> =
        withContext(dispatchers.io) {
            if (!config.isConfigured) {
                return@withContext VeloraResult.Success(current())
            }
            val userId = sessionManager.currentUserId()
                ?: return@withContext VeloraResult.Success(current())
            SafeCall.run(json) {
                sessionManager.validAccessToken()
                val rows = restApi.notifications(orFilter = "(user_id.eq.$userId,user_id.is.null)")
                val local = decode(context.notificationDataStore.data.first()[key])
                val readIds = local.filter { it.isRead }.map { it.id }.toSet()
                val merged = rows.mapNotNull { it.toStored(readIds) }
                save(merged.take(MAX_NOTIFICATIONS))
                current()
            }
        }

    override suspend fun markAsRead(notificationId: String) {
        withContext(dispatchers.io) {
            val local = decode(context.notificationDataStore.data.first()[key])
            val target = local.firstOrNull { it.id == notificationId } ?: return@withContext
            save(local.map { if (it.id == notificationId) it.copy(isRead = true) else it })

            if (!config.isConfigured) return@withContext
            val userId = sessionManager.currentUserId() ?: return@withContext
            runCatching {
                sessionManager.validAccessToken() ?: return@runCatching
                restApi.markNotificationRead(
                    idFilter = "eq.$notificationId",
                    userIdFilter = "eq.$userId",
                    body = NotificationRowDto(isRead = true),
                )
            }
        }
    }

    override suspend fun markAllAsRead() {
        withContext(dispatchers.io) {
            val local = decode(context.notificationDataStore.data.first()[key])
            save(local.map { it.copy(isRead = true) })

            if (!config.isConfigured) return@withContext
            val userId = sessionManager.currentUserId() ?: return@withContext
            runCatching {
                sessionManager.validAccessToken() ?: return@runCatching
                restApi.markAllNotificationsRead(
                    userIdFilter = "eq.$userId",
                    body = NotificationRowDto(isRead = true),
                )
            }
        }
    }

    override suspend fun dismiss(notificationId: String) {
        withContext(dispatchers.io) {
            val local = decode(context.notificationDataStore.data.first()[key])
            save(local.filterNot { it.id == notificationId })
            if (!config.isConfigured) return@withContext
            val userId = sessionManager.currentUserId() ?: return@withContext
            runCatching {
                sessionManager.validAccessToken() ?: return@runCatching
                restApi.deleteNotification(idFilter = "eq.$notificationId", userIdFilter = "eq.$userId")
            }
        }
    }

    override suspend fun clearLocal() {
        context.notificationDataStore.edit { it.remove(key) }
    }

    // -- helpers -------------------------------------------------------------

    private suspend fun current(): List<NotificationItem> =
        decode(context.notificationDataStore.data.first()[key])
            .map { it.toDomain() }
            .sortedByDescending { it.createdAtMillis }

    private suspend fun save(items: List<StoredNotification>) {
        val encoded = json.encodeToString(ListSerializer(StoredNotification.serializer()), items)
        context.notificationDataStore.edit { it[key] = encoded }
    }

    private fun decode(raw: String?): List<StoredNotification> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(StoredNotification.serializer()), raw)
        }.getOrDefault(emptyList())
    }
}

/** Maps a Postgres row onto the cached shape, keeping local read state. */
internal fun NotificationRowDto.toStored(alreadyReadIds: Set<String>): StoredNotification? {
    val rowId = id ?: return null
    return StoredNotification(
        id = rowId,
        title = title ?: "Velora",
        body = body,
        imageUrl = imageUrl,
        isRead = (isRead == true) || rowId in alreadyReadIds,
        createdAtMillis = parseIsoTimestamp(createdAt),
        target = targetFrom(data),
        mediaId = data?.get("media_id"),
    )
}

internal fun StoredNotification.toDomain(): NotificationItem = NotificationItem(
    id = id,
    title = title,
    body = body,
    imageUrl = imageUrl,
    isRead = isRead,
    createdAtMillis = createdAtMillis,
    target = runCatching { NotificationTarget.valueOf(target) }.getOrDefault(NotificationTarget.NOTHING),
    mediaId = mediaId,
)

/** `data.target` → [NotificationTarget]. */
private fun targetFrom(data: Map<String, String?>?): String = when (data?.get("target")?.lowercase()) {
    "movie" -> NotificationTarget.MOVIE.name
    "series", "tv" -> NotificationTarget.SERIES.name
    "home" -> NotificationTarget.HOME.name
    "my_list" -> NotificationTarget.MY_LIST.name
    "downloads" -> NotificationTarget.DOWNLOADS.name
    else -> NotificationTarget.NOTHING.name
}

/**
 * Parses the ISO-8601 timestamps PostgREST returns
 * (`2026-01-05T10:22:31.123456+00:00`) without pulling in a date library, so the
 * parsing is also usable in plain JVM unit tests.
 */
internal fun parseIsoTimestamp(value: String?): Long {
    if (value.isNullOrBlank()) return 0L
    return runCatching {
        val normalised = value.trim().replace(" ", "T")
        val datePart = normalised.substringBefore("T")
        val timePart = normalised.substringAfter("T")
        val year = datePart.substringBefore("-").toInt()
        val month = datePart.substringAfter("-").substringBefore("-").toInt()
        val day = datePart.substringAfterLast("-").toInt()
        val clock = timePart.takeWhile { it.isDigit() || it == ':' }
        val hour = clock.substringBefore(":").toInt()
        val minute = clock.substringAfter(":").substringBefore(":").toInt()
        val second = clock.substringAfterLast(":").take(2).toInt()
        java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
        }.timeInMillis
    }.getOrDefault(0L)
}
