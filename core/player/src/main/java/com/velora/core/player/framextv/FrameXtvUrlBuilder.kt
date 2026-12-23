package com.velora.core.player.framextv

/** frameXTV streaming providers, selectable at runtime through the embed. */
enum class FrameXtvProvider(val wire: String, val label: String) {
    AUTO("auto", "Auto"),
    VEGA("vega", "Vega"),
    NEBULA("nebula", "Nebula"),
    SIRIUS("sirius", "Sirius"),
    SOLIS("solis", "Solis"),
}

/**
 * frameXTV origins, in preference order. The service rotates between mirrors
 * when one is rate-limited or unavailable, so the player can fail over to the
 * next one instead of showing an error.
 */
object FrameXtvMirrors {
    val all: List<String> = listOf(
        "https://framextv.app",
        "https://framextv.cc",
        "https://framextv.xyz",
    )

    val default: String = all.first()

    /** The mirror after [current], wrapping around. */
    fun next(current: String): String {
        val index = all.indexOfFirst { it.equals(current, ignoreCase = true) }
        if (index < 0) return default
        return all[(index + 1) % all.size]
    }
}

/**
 * Everything needed to build a frameXTV embed URL.
 *
 * @param tmdbId TMDB id of the movie or series.
 * @param season season number — set together with [episode] for series.
 * @param episode episode number — set together with [season] for series.
 * @param startSeconds resume position; emitted as both `t` and `start`.
 * @param resumeFraction resume position as 0..1; emitted as `progress`.
 * @param accentColor brand colour for the player chrome (`color` param).
 * @param origin frameXTV origin, see [FrameXtvMirrors].
 */
data class FrameXtvEmbedRequest(
    val tmdbId: Int,
    val season: Int? = null,
    val episode: Int? = null,
    val autoplay: Boolean = true,
    val muted: Boolean = false,
    val startSeconds: Int? = null,
    val speed: Double? = null,
    val controls: Boolean = true,
    val provider: FrameXtvProvider = FrameXtvProvider.AUTO,
    val title: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val accentColor: String = DEFAULT_ACCENT_COLOR,
    val resumeFraction: Double? = null,
    val skipIntro: Boolean = false,
    val autoSkipIntro: Boolean = false,
    val origin: String = FrameXtvMirrors.default,
) {
    /** True when this request points at a single episode of a series. */
    val isEpisode: Boolean get() = season != null && episode != null

    companion object {
        /** Velora violet, used to tint the embed's own controls. */
        const val DEFAULT_ACCENT_COLOR = "#7C4DFF"
    }
}

/**
 * Builds frameXTV embed URLs.
 *
 * Movie: `https://framextv.app/embed/{tmdbId}`
 * Series: `https://framextv.app/embed/{tmdbId}/{season}/{episode}`
 *
 * The embed accepts the parameter names listed in [FrameXtvEmbedRequest]. Where
 * the service documents two spellings for the same value (`t` / `start`,
 * `server` / `provider`, `progress` / `resume`) both are emitted: unknown query
 * parameters are ignored by players, so sending both maximises compatibility
 * while staying a single source of truth in one place.
 */
object FrameXtvUrlBuilder {

    /** Builds the full embed URL, including query parameters. */
    fun build(request: FrameXtvEmbedRequest): String {
        val base = request.origin.trimEnd('/')
        val path = if (request.isEpisode) {
            "$base/embed/${request.tmdbId}/${request.season}/${request.episode}"
        } else {
            "$base/embed/${request.tmdbId}"
        }

        val params = LinkedHashMap<String, String>()
        params["autoplay"] = request.autoplay.asFlag()
        params["muted"] = request.muted.asFlag()
        params["controls"] = request.controls.asFlag()
        params["server"] = request.provider.wire
        params["provider"] = request.provider.wire

        request.startSeconds?.let { seconds ->
            if (seconds > 0) {
                params["t"] = seconds.toString()
                params["start"] = seconds.toString()
                params["resume"] = seconds.toString()
            }
        }
        request.speed?.let { speed ->
            if (speed > 0.0) params["speed"] = trimNumber(speed)
        }
        request.title?.takeIf { it.isNotBlank() }?.let { params["title"] = it }
        request.posterUrl?.takeIf { it.isNotBlank() }?.let { params["poster"] = it }
        request.backdropUrl?.takeIf { it.isNotBlank() }?.let { params["backdrop"] = it }
        request.accentColor.takeIf { it.isNotBlank() }?.let { params["color"] = it }
        request.resumeFraction?.let { fraction ->
            if (fraction > 0.0) params["progress"] = trimNumber(fraction.coerceIn(0.0, 1.0))
        }
        params["skipIntro"] = request.skipIntro.asFlag()
        params["autoskip"] = request.autoSkipIntro.asFlag()

        return buildString {
            append(path)
            append('?')
            params.entries.forEachIndexed { index, entry ->
                if (index > 0) append('&')
                append(entry.key)
                append('=')
                append(encode(entry.value))
            }
        }
    }

    /** Builds the base path without query parameters (useful for logging/tests). */
    fun embedPath(request: FrameXtvEmbedRequest): String {
        val base = request.origin.trimEnd('/')
        return if (request.isEpisode) {
            "$base/embed/${request.tmdbId}/${request.season}/${request.episode}"
        } else {
            "$base/embed/${request.tmdbId}"
        }
    }

    private fun Boolean.asFlag(): String = if (this) "1" else "0"

    /** 1.0 -> "1", 1.5 -> "1.5" (keeps URLs short and stable for tests). */
    private fun trimNumber(value: Double): String {
        val asLong = value.toLong()
        return if (value == asLong.toDouble()) asLong.toString() else value.toString()
    }

    /**
     * RFC 3986 percent-encoding. Done by hand (instead of `URLEncoder`) so
     * spaces become `%20` rather than `+`, which is what embeds expect.
     */
    internal fun encode(value: String): String = buildString(value.length) {
        for (byte in value.encodeToByteArray()) {
            val char = byte.toInt().toChar()
            val unreserved = char.isLetterOrDigit() && char.code < 128 ||
                char == '-' || char == '_' || char == '.' || char == '~'
            if (unreserved) {
                append(char)
            } else {
                append('%')
                append(HEX[(byte.toInt() shr 4) and 0x0F])
                append(HEX[byte.toInt() and 0x0F])
            }
        }
    }

    private const val HEX = "0123456789ABCDEF"
}
