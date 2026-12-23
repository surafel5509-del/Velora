package com.velora.feature.details

import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem

/** Immutable UI state for the Details screen. */
data class DetailsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    /** True when this build has no Supabase project configured. */
    val backendNotConfigured: Boolean = false,
    val details: MediaDetails? = null,
    val isInMyList: Boolean = false,
    val selectedSeasonNumber: Int? = null,
    val episodes: List<Episode> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    /** Where this title's download is, or null when it is not downloaded. */
    val downloadStatus: DownloadStatus? = null,
    /** 0..1 while bytes are being written, null when unknown. */
    val downloadProgress: Float? = null,
    /** One-shot confirmation shown in a snackbar, then cleared. */
    val message: String? = null,
) {
    val item: MediaItem? get() = details?.item

    val isSeries: Boolean get() = details?.seasons?.isNotEmpty() == true

    val isEmpty: Boolean get() = !isLoading && error == null && details == null

    /** True once the file is on the device and playable offline. */
    val isDownloaded: Boolean get() = downloadStatus == DownloadStatus.COMPLETED

    /** True while the download is queued or running. */
    val isDownloading: Boolean
        get() = downloadStatus == DownloadStatus.DOWNLOADING ||
            downloadStatus == DownloadStatus.QUEUED
}
