package com.velora.core.network.supabase.realtime

import com.velora.core.network.supabase.SupabaseConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** A row change pushed by Supabase Realtime. */
data class RealtimeChange(
    val table: String,
    val type: String,
    val record: JsonObject?,
)

/**
 * Minimal Supabase Realtime client (Phoenix protocol over a WebSocket).
 *
 * Velora subscribes to `postgres_changes` on `watch_progress` and
 * `notifications`, so a resume position saved on the phone shows up on the
 * tablet straight away and the notification bell updates without polling.
 *
 * The wire format is Supabase's documented one:
 *
 * ```
 * wss://<ref>.supabase.co/realtime/v1/websocket?apikey=<anon>&vsn=1.0.0
 * {"topic":"realtime:<topic>","event":"phx_join","payload":{...},"ref":"1"}
 * {"topic":"phoenix","event":"heartbeat","payload":{},"ref":"2"}   // every 25s
 * ```
 *
 * Parsing is deliberately tolerant: anything unrecognised is ignored rather
 * than crashing the app, because this channel is an optimisation — the app
 * still works when it never connects.
 */
@Singleton
class SupabaseRealtimeClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val config: SupabaseConfig,
    private val json: Json,
) {

    private var webSocket: WebSocket? = null
    private var ref: Long = 0

    private val _changes = MutableSharedFlow<RealtimeChange>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Row changes, as they arrive. */
    val changes: SharedFlow<RealtimeChange> = _changes.asSharedFlow()

    private val _connected = MutableSharedFlow<Boolean>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** True while the socket is open and joined. */
    val connected: SharedFlow<Boolean> = _connected.asSharedFlow()

    /**
     * Opens the socket and joins the channels for [userId] with the user's own
     * [accessToken], so Realtime applies the same Row Level Security rules as
     * a REST call.
     */
    fun connect(userId: String, accessToken: String) {
        if (!config.isConfigured) return
        if (webSocket != null) return

        val wsUrl = config.url.trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") +
            "/realtime/v1/websocket?apikey=${config.anonKey}&vsn=1.0.0"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(webSocket: WebSocket, response: Response) {
                    joinProgressChannel(webSocket, userId, accessToken)
                    joinNotificationChannel(webSocket, userId, accessToken)
                    _connected.tryEmit(true)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleMessage(text)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    this@SupabaseRealtimeClient.webSocket = null
                    _connected.tryEmit(false)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    this@SupabaseRealtimeClient.webSocket = null
                    _connected.tryEmit(false)
                }
            },
        )
    }

    /** Sends the Phoenix heartbeat. Call roughly every 25 seconds. */
    fun heartbeat() {
        val socket = webSocket ?: return
        socket.send(
            envelope(topic = "phoenix", event = "heartbeat", payload = buildJsonObject {}),
        )
    }

    /** Closes the socket and forgets the subscription. */
    fun disconnect() {
        webSocket?.close(1000, "bye")
        webSocket = null
        _connected.tryEmit(false)
    }

    // -- channel joins -------------------------------------------------------

    private fun joinProgressChannel(socket: WebSocket, userId: String, accessToken: String) {
        socket.send(
            joinMessage(
                topic = "realtime:velora-progress-$userId",
                table = "watch_progress",
                filter = "user_id=eq.$userId",
                accessToken = accessToken,
            ),
        )
    }

    private fun joinNotificationChannel(socket: WebSocket, userId: String, accessToken: String) {
        socket.send(
            joinMessage(
                topic = "realtime:velora-notifications-$userId",
                table = "notifications",
                // Broadcast rows have a null user_id, so no filter here — RLS
                // already limits what this socket may see.
                filter = null,
                accessToken = accessToken,
            ),
        )
    }

    private fun joinMessage(
        topic: String,
        table: String,
        filter: String?,
        accessToken: String,
    ): String {
        val change = buildJsonObject {
            put("event", "*")
            put("schema", "public")
            put("table", table)
            if (filter != null) put("filter", filter)
        }
        val payload = buildJsonObject {
            put(
                "config",
                buildJsonObject {
                    put("postgres_changes", buildJsonArray { add(change) })
                },
            )
            put("access_token", accessToken)
        }
        return envelope(topic = topic, event = "phx_join", payload = payload)
    }

    private fun envelope(topic: String, event: String, payload: JsonObject): String {
        ref += 1
        val message = buildJsonObject {
            put("topic", topic)
            put("event", event)
            put("payload", payload)
            put("ref", ref.toString())
        }
        return json.encodeToString(JsonObject.serializer(), message)
    }

    private fun handleMessage(text: String) {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        val event = root["event"]?.jsonPrimitive?.contentOrNullSafe() ?: return
        if (event != "postgres_changes") return
        val payload = root["payload"]?.jsonObject ?: return
        val data = payload["data"]?.jsonObject ?: return
        val type = data["type"]?.jsonPrimitive?.contentOrNullSafe() ?: "UPDATE"
        val table = data["table"]?.jsonPrimitive?.contentOrNullSafe() ?: return
        val record = data["record"]?.jsonObject
        _changes.tryEmit(RealtimeChange(table = table, type = type, record = record))
    }

    private fun kotlinx.serialization.json.JsonPrimitive.contentOrNullSafe(): String? =
        runCatching { content }.getOrNull()
}
