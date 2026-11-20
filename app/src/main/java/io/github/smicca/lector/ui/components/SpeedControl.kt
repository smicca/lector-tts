package io.github.smicca.lector.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.smicca.lector.feature.main.presentation.SpeedStep

private val SpeedPresets = listOf(0.75f, 1.00f, 1.25f, 1.50f)
private val TrackHeight = 4.dp
private val ThumbSize = 20.dp
private val ThumbRing = 3.dp
private val PresetHeight = 32.dp
private val StepperHeight = 36.dp
private val StepperButtonWidth = 48.dp
private val StepperValueWidth = 64.dp
private val TouchTarget = 48.dp

private fun formatSpeed(speed: Float) = "${"%.2f".format(speed)}x"

/**
 * Speed heading with a -/value/+ stepper, a slim continuous slider, and preset buttons.
 * Every control writes through [onSpeedChange]; [speed] from the ViewModel is the only state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedControl(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Speed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            SpeedStepper(speed = speed, onSpeedChange = onSpeedChange)
        }

        val primary = MaterialTheme.colorScheme.primary
        val inactiveTrack = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        // Continuous slider so 0.05x stepper values sit exactly under the thumb; drags still
        // round to the original 0.1x precision.
        Slider(
            value = speed,
            onValueChange = { onSpeedChange(SpeedStep.fromSlider(it)) },
            valueRange = SpeedStep.MIN..SpeedStep.MAX,
            modifier = Modifier
                .fillMaxWidth()
                .extendByThumb()
                .testTag("listen:slider_speed")
                .semantics { stateDescription = formatSpeed(speed) },
            thumb = { SpeedThumb(primary) },
            track = { state -> SpeedTrack(state, primary, inactiveTrack) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (preset in SpeedPresets) {
                SpeedPresetButton(
                    label = formatSpeed(preset),
                    selected = kotlin.math.abs(speed - preset) < 0.04f,
                    onClick = { onSpeedChange(preset) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("listen:btn_speed_${"%.2f".format(preset).replace('.', '_')}")
                )
            }
        }
    }
}

// The row is a full 48dp tall for touch; the outlined pill is drawn in the middle 36dp band.
@Composable
private fun SpeedStepper(speed: Float, onSpeedChange: (Float) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .height(TouchTarget)
            .drawBehind {
                val stroke = 1.dp.toPx()
                val top = (size.height - StepperHeight.toPx()) / 2
                val pill = Size(size.width, StepperHeight.toPx())
                val radius = CornerRadius(8.dp.toPx())
                val side = StepperButtonWidth.toPx()
                drawRoundRect(colors.surfaceVariant, Offset(0f, top), pill, radius)
                drawRect(colors.surface, Offset(side, top), Size(size.width - 2 * side, pill.height))
                drawLine(colors.outline, Offset(side, top), Offset(side, top + pill.height), stroke)
                drawLine(
                    colors.outline,
                    Offset(size.width - side, top),
                    Offset(size.width - side, top + pill.height),
                    stroke
                )
                drawRoundRect(
                    colors.outline,
                    Offset(stroke / 2, top + stroke / 2),
                    Size(size.width - stroke, pill.height - stroke),
                    radius,
                    style = Stroke(stroke)
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(
            icon = Icons.Filled.Remove,
            description = "Slower",
            enabled = SpeedStep.canDecrease(speed),
            onClick = { onSpeedChange(SpeedStep.decrease(speed)) },
            tag = "listen:btn_speed_decrease"
        )
        Box(
            modifier = Modifier
                .width(StepperValueWidth)
                .fillMaxHeight()
                .semantics { liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formatSpeed(speed),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1
            )
        }
        StepperButton(
            icon = Icons.Filled.Add,
            description = "Faster",
            enabled = SpeedStep.canIncrease(speed),
            onClick = { onSpeedChange(SpeedStep.increase(speed)) },
            tag = "listen:btn_speed_increase"
        )
    }
}

@Composable
private fun StepperButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val tint = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(width = StepperButtonWidth, height = TouchTarget)
            .testTag(tag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 20.dp),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(20.dp)
        )
    }
}

// Light centre with a primary ring, as in the reference; fixed white keeps the ring readable
// against both themes' tracks.
@Composable
private fun SpeedThumb(ring: Color) {
    Box(
        modifier = Modifier
            .size(ThumbSize)
            .background(Color.White, CircleShape)
            .border(ThumbRing, ring, CircleShape)
    )
}

// Continuous rounded track; the Slider already insets it by half the thumb width,
// so the active end lines up with the thumb centre.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedTrack(state: SliderState, active: Color, inactive: Color) {
    val range = state.valueRange
    val fraction = ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(TrackHeight)
    ) {
        val y = size.height / 2
        val stroke = size.height
        val inset = stroke / 2
        drawLine(inactive, Offset(inset, y), Offset(size.width - inset, y), stroke, StrokeCap.Round)
        val activeEnd = (size.width * fraction).coerceAtLeast(inset)
        drawLine(active, Offset(inset, y), Offset(activeEnd, y), stroke, StrokeCap.Round)
    }
}

// Material insets the track by half the thumb on each side; widening the slider by one thumb
// lets the track ends line up with the heading and preset edges, as in the reference.
private fun Modifier.extendByThumb(): Modifier = layout { measurable, constraints ->
    val extra = ThumbSize.roundToPx()
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-extra / 2, 0)
    }
}

// 48dp touch target around a 32dp visual button.
@Composable
private fun SpeedPresetButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .height(TouchTarget)
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(PresetHeight),
            shape = shape,
            color = if (selected) colors.primary.copy(alpha = 0.18f) else Color.Transparent,
            border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}
