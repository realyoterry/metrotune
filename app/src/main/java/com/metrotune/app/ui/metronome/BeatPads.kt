package com.metrotune.app.ui.metronome

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrotune.app.R
import com.metrotune.app.domain.AccentLevel
import com.metrotune.app.ui.theme.Amber
import com.metrotune.app.ui.theme.Periwinkle
import com.metrotune.app.ui.theme.TextLow

/**
 * One pad per beat. The fill height shows the accent level (empty = muted, half = normal,
 * full amber = accent) and the playing beat is highlighted with a bright outline.
 */
@Composable
fun BeatPads(
    accents: List<AccentLevel>,
    currentBeat: Int,
    isPlaying: Boolean,
    onCycle: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = accents.size
    val perRow = if (count <= 8) count else (count + 1) / 2
    val rows = accents.withIndex().toList().chunked(perRow)

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val gap = 10.dp
        val padWidth = ((maxWidth - gap * (perRow - 1)) / perRow).coerceAtMost(72.dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { (index, level) ->
                        BeatPad(
                            number = index + 1,
                            level = level,
                            active = isPlaying && index == currentBeat,
                            width = padWidth,
                            onClick = { onCycle(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BeatPad(
    number: Int,
    level: AccentLevel,
    active: Boolean,
    width: Dp,
    onClick: () -> Unit,
) {
    val fillFraction by animateFloatAsState(
        targetValue = when (level) {
            AccentLevel.NONE -> 0f
            AccentLevel.NORMAL -> 0.55f
            AccentLevel.HIGH -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "fill",
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )
    val glow by animateFloatAsState(if (active) 1f else 0.62f, label = "glow")

    val fillColor = if (level == AccentLevel.HIGH) Amber else Periwinkle
    val numberColor = when (level) {
        AccentLevel.HIGH -> Color(0xFF2A1A00)
        AccentLevel.NORMAL -> MaterialTheme.colorScheme.onSurface
        AccentLevel.NONE -> TextLow
    }
    val shape = MaterialTheme.shapes.medium
    val levelName = when (level) {
        AccentLevel.NONE -> stringResource(R.string.accent_none)
        AccentLevel.NORMAL -> stringResource(R.string.accent_normal)
        AccentLevel.HIGH -> stringResource(R.string.accent_high)
    }
    val description = stringResource(R.string.beat_desc, number, levelName)

    Box(
        modifier = Modifier
            .size(width = width, height = width * 1.3f)
            .scale(scale)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                border = if (active) BorderStroke(2.5.dp, Color.White) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(fillFraction)
                .background(fillColor.copy(alpha = glow)),
        )
        Text(
            text = number.toString(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = numberColor,
        )
    }
}
