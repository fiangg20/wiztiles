package com.bases.wiztiles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun iconRes(key: String): Int = when (key) {
    "moon" -> R.drawable.ic_moon
    "sun" -> R.drawable.ic_sun
    "drop" -> R.drawable.ic_drop
    "sparkle" -> R.drawable.ic_sparkle
    "home" -> R.drawable.ic_home
    else -> R.drawable.ic_bulb
}

fun kindLabel(kind: DeviceKind): String = when (kind) {
    DeviceKind.RGB -> "Color"
    DeviceKind.TUNABLE -> "Tunable white"
    DeviceKind.DIMMABLE -> "Dimmable"
    DeviceKind.PLUG -> "Plug"
    DeviceKind.UNKNOWN -> "Light"
}

fun actionLabel(kind: ActionKind): String = when (kind) {
    ActionKind.TOGGLE -> "Power toggle"
    ActionKind.LOOKS -> "Cycle looks"
    ActionKind.BRIGHTNESS -> "Brightness steps"
    ActionKind.OFF -> "Turn off"
}

fun lookColor(look: Look): Color? = when (look.mode) {
    LookMode.TEMP -> lerp(
        Color(0xFFFFB46B),
        Color(0xFFCFE3FF),
        ((look.temp - 2200) / 4300f).coerceIn(0f, 1f),
    )
    LookMode.COLOR -> Color((0xFF shl 24) or look.color)
    LookMode.SCENE -> null
}

fun lookDetail(look: Look): String {
    val base = when (look.mode) {
        LookMode.TEMP -> "White ${look.temp} K"
        LookMode.COLOR -> "Color"
        LookMode.SCENE -> "Scene: ${Presets.sceneName(look.sceneId)}"
    }
    return if (look.dimming > 0) "$base · ${look.dimming}%" else base
}

fun slotSummary(slot: TileSlot, devices: List<WizDevice>): String {
    val action = when (slot.kind) {
        ActionKind.TOGGLE -> "Power toggle"
        ActionKind.OFF -> "Turn off"
        ActionKind.BRIGHTNESS -> "Brightness " + slot.levels.sorted().joinToString(" · ") { "$it%" }
        ActionKind.LOOKS -> "Looks: " + slot.looks.joinToString(" · ") { it.name }
    }
    val who = if (slot.targets.isEmpty()) {
        "All devices"
    } else {
        devices.filter { it.id in slot.targets }.joinToString(", ") { it.name }.ifBlank { "All devices" }
    }
    return "$action\n$who"
}

/** A flat tonal container. No shadows, no gradients. */
@Composable
fun Tonal(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var m = modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .background(MaterialTheme.colorScheme.surfaceContainer)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(modifier = m.padding(16.dp), content = content)
}

@Composable
fun Swatch(look: Look, size: Dp = 36.dp) {
    val color = lookColor(look)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color ?: MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (color == null) {
            Icon(
                painter = painterResource(R.drawable.ic_sparkle),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(size / 2),
            )
        }
    }
}
