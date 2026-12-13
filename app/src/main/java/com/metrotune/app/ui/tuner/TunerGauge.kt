package com.metrotune.app.ui.tuner

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrotune.app.R
import com.metrotune.app.domain.PitchMath
import com.metrotune.app.ui.theme.Amber
import com.metrotune.app.ui.theme.Coral
import com.metrotune.app.ui.theme.Mint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Gauge colour for a given offset: mint when in tune, amber when close, coral when far off. */
fun centsColor(cents: Double?, idle: Color): Color = when {
    cents == null -> idle
    abs(cents) <= PitchMath.IN_TUNE_CENTS -> Mint
    abs(cents) <= 15.0 -> Amber
    else -> Coral
}

/**
 * Semicircular cents gauge: -50 (flat) on the left, 0 at the top, +50 (sharp) on the right.
 * The needle and arc turn green inside +/-5 cents.
 */
@Composable
fun TunerGauge(cents: Double?, modifier: Modifier = Modifier) {
    val idleColor = MaterialTheme.colorScheme.outline
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant

    val target = (cents ?: 0.0).coerceIn(-50.0, 50.0).toFloat()
    val needle by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "needle",
    )
    val accent by animateColorAsState(centsColor(cents, idleColor), label = "gaugeColor")
    val gaugeDescription = stringResource(R.string.tuner_gauge_desc)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.75f)
            .semantics { contentDescription = gaugeDescription },
    ) {
        val sweep = 60f // degrees either side of vertical
        val center = Offset(size.width / 2f, size.height * 0.94f)
        val radius = min(size.width * 0.5f, size.height * 0.84f)
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val trackWidth = 14.dp.toPx()

        fun direction(centsValue: Float): Offset {
            val rad = ((-90f + centsValue / 50f * sweep) * PI / 180.0)
            return Offset(cos(rad).toFloat(), sin(rad).toFloat())
        }

        // Track and in-tune zone.
        drawArc(
            color = trackColor, startAngle = -90f - sweep, sweepAngle = sweep * 2f, useCenter = false,
            topLeft = arcTopLeft, size = arcSize, style = Stroke(trackWidth, cap = StrokeCap.Round),
        )
        val zone = (PitchMath.IN_TUNE_CENTS / 50.0 * sweep).toFloat()
        drawArc(
            color = Mint.copy(alpha = if (cents != null && abs(cents) <= PitchMath.IN_TUNE_CENTS) 1f else 0.35f),
            startAngle = -90f - zone, sweepAngle = zone * 2f, useCenter = false,
            topLeft = arcTopLeft, size = arcSize, style = Stroke(trackWidth, cap = StrokeCap.Butt),
        )

        // Tick marks every 5 cents; longer every 10 and at centre.
        for (c in -50..50 step 5) {
            val dir = direction(c.toFloat())
            val major = c % 10 == 0
            val length = if (c == 0) 26.dp.toPx() else if (major) 18.dp.toPx() else 10.dp.toPx()
            val outer = radius - trackWidth / 2f - 8.dp.toPx()
            drawLine(
                color = if (c == 0) Mint else tickColor.copy(alpha = if (major) 0.9f else 0.5f),
                start = center + dir * outer,
                end = center + dir * (outer - length),
                strokeWidth = if (major) 2.5.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Needle.
        val tip = center + direction(needle) * (radius - trackWidth / 2f - 6.dp.toPx())
        drawLine(accent, center, tip, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(accent, radius = 11.dp.toPx(), center = center)
        drawCircle(Color(0xFF0A0D12), radius = 4.5.dp.toPx(), center = center)
    }
}
