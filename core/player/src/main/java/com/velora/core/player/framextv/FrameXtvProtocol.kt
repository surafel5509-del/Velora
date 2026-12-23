package com.velora.core.player.framextv

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * Commands Velora can send to a frameXTV embed via `postMessage`.
 *
 * Wire format (documented in `docs/PLAYER.md`):
 * `{ "source": "velora", "action": "<action>", ...payload }`
 */
sealed interface FrameXtvCommand {

    /** Start or resume playback. */
    data object Play : FrameXtvCommand

    /** Pause playback. */
    data object Pause : FrameXtvCommand

    /** Restart the current item from the beginning. */
    data object Restart : FrameXtvCommand

    /** Jump to an absolute position in seconds. */
    data class Seek(val seconds: Double) : FrameXtvCommand

    /** Jump forwards (positive) or backwards (negative) by N seconds. */
    data class SeekBy(val deltaSeconds: Double) : FrameXtvCommand

    /** Set volume, 0.0..1.0. */
    data class SetVolume(val volume: Double) : FrameXtvCommand

    /** Set playback speed, e.g. 0.5, 1.0, 1.5, 2.0. */
    data class SetSpeed(val speed: Double) : FrameXtvCommand

    /** Switch streaming provider. */
    data class SetProvider(val provider: FrameXtvProvider) : FrameXtvCommand

    /** Select a subtitle track by language tag, or null to turn subtitles off. */
    data class SetSubtitle(val language: String?) : FrameXtvCommand

    /** Load another episode of the current series. */
    data class SetEpisode(val season: Int, val episode: Int) : FrameXtvCommand

    /** Advance to the next episode. */
    data object NextEpisode : FrameXtvCommand

    /** Ask the embed to reply with its current state. */
    data object GetState : FrameXtvCommand
}

/**
 * Events a frameXTV embed posts back to the host page.
 *
 * The service emits `frameXTV:ready`, `frameXTV:progress`,
 * `frameXTV:episodechange`, `frameXTV:play`, `frameXTV:pause` and
 * `frameXTV:ended`. Parsing is deliberately tolerant: prefixed and bare names
 * are both accepted, and numeric fields are read from several common key
 * spellings, so a small change on the player side does not break the app.
 */
sealed interface FrameXtvEvent {

    /** The player is loaded and accepts commands. */
    data class Ready(val durationSeconds: Double?) : FrameXtvEvent

    /** Periodic playback progress, used for resume and the seek bar. */
    data class Progress(
        val positionSeconds: Double,
        val durationSeconds: Double?,
        val fraction: Double?,
    ) : FrameXtvEvent

    /** The embed moved to another episode (autoplay next). */
    data class EpisodeChange(val season: Int?, val episode: Int?) : FrameXtvEvent

    /** Playback started or resumed. */
    data object Playing : FrameXtvEvent

    /** Playback paused. */
    data object Paused : FrameXtvEvent

    /** Playback finished. */
    data object Ended : FrameXtvEvent

    /** Current state reply, sent after [FrameXtvCommand.GetState]. */
    data class State(
        val positionSeconds: Double?,
        val durationSeconds: Double?,
        val isPlaying: Boolean?,
        val provider: String?,
    ) : FrameXtvEvent

    /** The host page's watchdog fired: the embed never became ready. */
    data object TimedOut : FrameXtvEvent

    /** Anything the embed sent that Velora does not model yet. */
    data class Unknown(val type: String, val raw: String) : FrameXtvEvent
}

/** Encodes commands and decodes events for the frameXTV `postMessage` bridge. */
object FrameXtvProtocol {

    private const val SOURCE = "velora"
    private const val PREFIX = "framextv:"

    private val json = Json { ignoreUnknownKeys = true }

    /** Serialises a command into the JSON envelope posted to the embed. */
    fun encode(command: FrameXtvCommand): String {
        val payload = buildJsonObject {
            put("source", SOURCE)
            when (command) {
                FrameXtvCommand.Play -> put("action", "play")
                FrameXtvCommand.Pause -> put("action", "pause")
                FrameXtvCommand.Restart -> put("action", "restart")
                FrameXtvCommand.NextEpisode -> put("action", "nextEpisode")
                FrameXtvCommand.GetState -> put("action", "getState")
                is FrameXtvCommand.Seek -> {
                    put("action", "seek")
                    put("seconds", command.seconds)
                    put("value", command.seconds)
                }
                is FrameXtvCommand.SeekBy -> {
                    put("action", "seekBy")
                    put("seconds", command.deltaSeconds)
                    put("value", command.deltaSeconds)
                }
                is FrameXtvCommand.SetVolume -> {
                    val volume = command.volume.coerceIn(0.0, 1.0)
                    put("action", "setVolume")
                    put("volume", volume)
                    put("value", volume)
                }
                is FrameXtvCommand.SetSpeed -> {
                    put("action", "setSpeed")
                    put("speed", command.speed)
                    put("value", command.speed)
                }
                is FrameXtvCommand.SetProvider -> {
                    put("action", "setProvider")
                    put("provider", command.provider.wire)
                    put("value", command.provider.wire)
                }
                is FrameXtvCommand.SetSubtitle -> {
                    put("action", "setSubtitle")
                    put("language", command.language ?: "off")
                    put("value", command.language ?: "off")
                }
                is FrameXtvCommand.SetEpisode -> {
                    put("action", "setEpisode")
                    put("season", command.season)
                    put("episode", command.episode)
                }
            }
        }
        return payload.toString()
    }

    /**
     * Parses a raw `postMessage` payload from the embed. Non-JSON payloads and
     * unknown event names never throw — they come back as
     * [FrameXtvEvent.Unknown] so the player keeps running.
     */
    fun decode(raw: String?): FrameXtvEvent {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return FrameXtvEvent.Unknown("", "")

        val element = runCatching { json.parseToJsonElement(text) }.getOrNull()
            ?: return FrameXtvEvent.Unknown("", text)

        val obj = element as? JsonObject ?: return FrameXtvEvent.Unknown("", text)
        // Some players wrap the event payload in a `data` object.
        val body = obj["data"] as? JsonObject ?: obj

        val rawType = body.stringOrNull("type")
            ?: body.stringOrNull("event")
            ?: body.stringOrNull("action")
            ?: obj.stringOrNull("type")
            ?: obj.stringOrNull("event")
            ?: ""

        val type = rawType
            .lowercase()
            .removePrefix(PREFIX)
            .removePrefix("velora:")

        return when (type) {
            "ready" -> FrameXtvEvent.Ready(body.doubleOrNull("duration"))

            "progress", "timeupdate" -> FrameXtvEvent.Progress(
                positionSeconds = body.doubleOrNull("position")
                    ?: body.doubleOrNull("currentTime")
                    ?: body.doubleOrNull("time")
                    ?: body.doubleOrNull("seconds")
                    ?: 0.0,
                durationSeconds = body.doubleOrNull("duration"),
                fraction = body.doubleOrNull("progress") ?: body.doubleOrNull("fraction"),
            )

            "episodechange", "episode" -> FrameXtvEvent.EpisodeChange(
                season = body.intOrNull("season") ?: body.intOrNull("seasonNumber"),
                episode = body.intOrNull("episode") ?: body.intOrNull("episodeNumber"),
            )

            "play", "playing" -> FrameXtvEvent.Playing

            "pause", "paused" -> FrameXtvEvent.Paused

            "ended", "end", "finished" -> FrameXtvEvent.Ended

            "state" -> FrameXtvEvent.State(
                positionSeconds = body.doubleOrNull("position")
                    ?: body.doubleOrNull("currentTime"),
                durationSeconds = body.doubleOrNull("duration"),
                isPlaying = body.booleanOrNull("playing") ?: body.booleanOrNull("isPlaying"),
                provider = body.stringOrNull("provider") ?: body.stringOrNull("server"),
            )

            "timeout" -> FrameXtvEvent.TimedOut

            else -> FrameXtvEvent.Unknown(type, text)
        }
    }

    // -- small JSON helpers --------------------------------------------------

    private fun JsonObject.primitive(key: String): JsonPrimitive? =
        this[key] as? JsonPrimitive

    private fun JsonObject.stringOrNull(key: String): String? =
        primitive(key)?.contentOrNull

    private fun JsonObject.doubleOrNull(key: String): Double? {
        val primitive = primitive(key) ?: return null
        return primitive.doubleOrNull ?: primitive.contentOrNull?.toDoubleOrNull()
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val primitive = primitive(key) ?: return null
        return primitive.intOrNull ?: primitive.contentOrNull?.toIntOrNull()
    }

    private fun JsonObject.booleanOrNull(key: String): Boolean? =
        primitive(key)?.contentOrNull?.toBooleanStrictOrNull()
}
