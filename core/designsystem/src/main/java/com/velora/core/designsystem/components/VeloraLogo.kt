package com.velora.core.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraPrimary

/**
 * The Velora mark: a play triangle formed by a beam of light.
 *
 * A bright beam (white core with an amber glow) travels around the triangle
 * outline, which is drawn with the brand violet→amber gradient over a soft
 * violet halo. Set [animated] to false for a static mark (e.g. in lists).
 *
 * Callers control the size, e.g. `Modifier.size(120.dp)`; 96dp is the default.
 */
@Composable
fun VeloraLogo(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    contentDescription: String? = "Velora",
) {
    val beamFraction: Float = if (animated) {
        val transition = rememberInfiniteTransition(label = "veloraLogoBeam")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 2800
                    0f at 0
                    1f at 2000
                    1f at 2800
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "veloraLogoBeamFraction",
        )
        value
    } else {
        0f
    }

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Canvas(modifier = Modifier.size(96.dp).then(modifier).then(semanticsModifier)) {
        val extent = size.minDimension
        // Triangle vertices in unit space, scaled to the canvas.
        val a = Offset(0.32f * extent, 0.24f * extent)
        val b = Offset(0.32f * extent, 0.76f * extent)
        val c = Offset(0.76f * extent, 0.50f * extent)
        val points = listOf(a, b, c)
        val center = Offset(extent * 0.5f, extent * 0.5f)

        // Soft violet halo behind the mark.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(VeloraPrimary.copy(alpha = 0.28f), Color.Transparent),
                center = center,
                radius = extent * 0.55f,
            ),
            radius = extent * 0.55f,
            center = center,
        )

        // Triangle outline path.
        val path = Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
            close()
        }

        // Subtle interior fill so it reads as a play button.
        drawPath(path, color = VeloraPrimary.copy(alpha = 0.08f))

        // Gradient outline (violet → amber) with rounded joins.
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(VeloraPrimary, VeloraAccent),
                start = Offset(0f, 0f),
                end = Offset(extent, extent),
            ),
            style = Stroke(
                width = extent * 0.07f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Traveling beam: sample the path so it follows the corners.
        val perimeter = perimeterOf(points)
        val beamLength = perimeter * 0.22f
        val head = beamFraction * perimeter
        val samples = 13
        val beamPoints = (0..samples).map { i ->
            pointAt(points, head + beamLength * i / samples)
        }
        val beamPath = Path().apply {
            moveTo(beamPoints.first().x, beamPoints.first().y)
            beamPoints.drop(1).forEach { lineTo(it.x, it.y) }
        }
        // Amber glow underlay, then a bright white core.
        drawPath(
            path = beamPath,
            color = VeloraAccent.copy(alpha = 0.35f),
            style = Stroke(
                width = extent * 0.10f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawPath(
            path = beamPath,
            color = Color.White,
            style = Stroke(
                width = extent * 0.035f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        // Bright head dot.
        drawCircle(
            color = Color.White,
            radius = extent * 0.035f,
            center = beamPoints.last(),
        )
    }
}

private fun segmentLength(from: Offset, to: Offset): Float = (to - from).getDistance()

private fun perimeterOf(points: List<Offset>): Float =
    points.indices.sumOf { i ->
        segmentLength(points[i], points[(i + 1) % points.size]).toDouble()
    }.toFloat()

/** Point at [distance] along the closed polygon through [points] (wraps). */
private fun pointAt(points: List<Offset>, distance: Float): Offset {
    val perimeter = perimeterOf(points)
    var remaining = ((distance % perimeter) + perimeter) % perimeter
    for (i in points.indices) {
        val from = points[i]
        val to = points[(i + 1) % points.size]
        val length = segmentLength(from, to)
        if (remaining <= length) {
            val fraction = if (length == 0f) 0f else remaining / length
            return from + (to - from) * fraction
        }
        remaining -= length
    }
    return points.first()
}
