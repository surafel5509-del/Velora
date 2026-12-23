package com.velora.feature.player

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** Seconds skipped by a double tap on either side of the video. */
const val DOUBLE_TAP_SEEK_SECONDS = 10L

/**
 * Gesture layer for the player surface:
 *
 *  * single tap — show or hide the controls;
 *  * double tap right / left — seek forward / back by
 *    [DOUBLE_TAP_SEEK_SECONDS];
 *  * vertical drag on the left half — screen brightness;
 *  * vertical drag on the right half — media volume.
 *
 * Deltas are reported as a fraction of the screen height (positive = up /
 * louder / brighter) so the caller can clamp them against the system range.
 */
@Composable
fun playerGestureModifier(
    onTap: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onBrightnessDelta: (Float) -> Unit,
    onVolumeDelta: (Float) -> Unit,
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTapSeek)
    val currentOnBrightness by rememberUpdatedState(onBrightnessDelta)
    val currentOnVolume by rememberUpdatedState(onVolumeDelta)

    return Modifier
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { currentOnTap() },
                onDoubleTap = { offset ->
                    val forward = offset.x > size.width / 2f
                    currentOnDoubleTap(
                        if (forward) DOUBLE_TAP_SEEK_SECONDS else -DOUBLE_TAP_SEEK_SECONDS
                    )
                },
            )
        }
        .pointerInput(Unit) {
            detectVerticalDragGestures { change, dragAmount ->
                // Dragging up increases the value.
                val delta = -dragAmount / size.height.toFloat()
                if (change.position.x < size.width / 2f) {
                    currentOnBrightness(delta)
                } else {
                    currentOnVolume(delta)
                }
            }
        }
}
