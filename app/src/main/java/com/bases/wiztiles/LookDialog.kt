package com.bases.wiztiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Builds one "look": a white temperature, a colour, or a WiZ scene, with optional brightness. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookDialog(onDismiss: () -> Unit, onAdd: (Look) -> Unit) {
    var mode by remember { mutableStateOf(LookMode.TEMP) }
    var temp by remember { mutableFloatStateOf(2700f) }
    var hue by remember { mutableFloatStateOf(220f) }
    var scene by remember { mutableIntStateOf(6) }
    var setDim by remember { mutableStateOf(true) }
    var dim by remember { mutableFloatStateOf(60f) }
    var name by remember { mutableStateOf("") }

    val kelvin = (temp / 100f).roundToInt() * 100
    val autoName = when (mode) {
        LookMode.TEMP -> "White $kelvin K"
        LookMode.COLOR -> "Color ${hue.roundToInt()}°"
        LookMode.SCENE -> Presets.sceneName(scene)
    }
    val preview = Look(autoName, mode, temp = kelvin, color = Presets.hueRgb(hue), sceneId = scene)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add look") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == LookMode.TEMP,
                        onClick = {
                            mode = LookMode.TEMP
                            setDim = true
                        },
                        label = { Text("White") },
                    )
                    FilterChip(
                        selected = mode == LookMode.COLOR,
                        onClick = {
                            mode = LookMode.COLOR
                            setDim = true
                        },
                        label = { Text("Color") },
                    )
                    FilterChip(
                        selected = mode == LookMode.SCENE,
                        onClick = {
                            mode = LookMode.SCENE
                            setDim = false
                        },
                        label = { Text("Scene") },
                    )
                }

                when (mode) {
                    LookMode.TEMP -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Swatch(preview)
                            Spacer(Modifier.width(12.dp))
                            Text("$kelvin K", style = MaterialTheme.typography.titleMedium)
                        }
                        Slider(
                            value = temp,
                            onValueChange = { temp = it },
                            valueRange = 2200f..6500f,
                        )
                    }

                    LookMode.COLOR -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Swatch(preview)
                            Spacer(Modifier.width(12.dp))
                            Text("Hue ${hue.roundToInt()}°", style = MaterialTheme.typography.titleMedium)
                        }
                        Slider(
                            value = hue,
                            onValueChange = { hue = it },
                            valueRange = 0f..360f,
                        )
                    }

                    LookMode.SCENE -> {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Presets.scenes.forEach { (id, sceneLabel) ->
                                    FilterChip(
                                        selected = scene == id,
                                        onClick = { scene = id },
                                        label = { Text(sceneLabel) },
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = setDim, onCheckedChange = { setDim = it })
                    Spacer(Modifier.width(12.dp))
                    Text("Set brightness", style = MaterialTheme.typography.bodyLarge)
                }
                if (setDim) {
                    Text(
                        "${dim.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = dim,
                        onValueChange = { dim = it },
                        valueRange = 10f..100f,
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Name (optional)") },
                    placeholder = { Text(autoName) },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(
                        Look(
                            name = name.trim().ifBlank { autoName },
                            mode = mode,
                            temp = kelvin,
                            color = Presets.hueRgb(hue),
                            sceneId = if (mode == LookMode.SCENE) scene else 0,
                            dimming = if (setDim) dim.roundToInt() else 0,
                        ),
                    )
                },
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
