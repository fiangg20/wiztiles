package com.bases.wiztiles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlotEditor(vm: AppViewModel, index: Int, padding: PaddingValues, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val original = vm.slots[index]

    var label by remember { mutableStateOf(original.label) }
    var icon by remember { mutableStateOf(original.icon) }
    var kind by remember { mutableStateOf(original.kind) }
    var targets by remember { mutableStateOf(original.targets) }
    var looks by remember { mutableStateOf(original.looks) }
    var levels by remember { mutableStateOf(original.levels) }
    var pickLook by remember { mutableStateOf(false) }

    fun build(): TileSlot = TileSlot(
        label = label.trim().ifBlank { "Wiz" },
        icon = icon,
        kind = kind,
        targets = targets,
        looks = looks,
        levels = levels.ifEmpty { listOf(100) },
    )

    val canSave = kind != ActionKind.LOOKS || looks.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding() + 24.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Wiz tile ${index + 1}", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Choose what this tile does when you tap it.",
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurfaceVariant,
            )
        }

        Section("Name") {
            OutlinedTextField(
                value = label,
                onValueChange = { if (it.length <= 14) label = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Section("Icon") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Presets.tileIcons.forEach { key ->
                    val selected = key == icon
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (selected) cs.primaryContainer else cs.surfaceContainerHigh)
                            .clickable { icon = key },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes(key)),
                            contentDescription = null,
                            tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        Section("Action") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(ActionKind.TOGGLE, ActionKind.LOOKS, ActionKind.BRIGHTNESS, ActionKind.OFF).forEach { k ->
                    FilterChip(
                        selected = kind == k,
                        onClick = { kind = k },
                        label = { Text(actionLabel(k)) },
                    )
                }
            }
        }

        Section("Devices") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = targets.isEmpty(),
                    onClick = { targets = emptyList() },
                    label = { Text("All devices") },
                )
                vm.devices.forEach { d ->
                    FilterChip(
                        selected = d.id in targets,
                        onClick = { targets = if (d.id in targets) targets - d.id else targets + d.id },
                        label = { Text(d.name) },
                    )
                }
            }
        }

        if (kind == ActionKind.LOOKS) {
            Section("Looks, in tap order") {
                if (looks.isEmpty()) {
                    Text(
                        "Add at least one look.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
                looks.forEachIndexed { i, look ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Swatch(look)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(look.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                lookDetail(look),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { looks = looks.filterIndexed { j, _ -> j != i } }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove look")
                        }
                    }
                }
                OutlinedButton(onClick = { pickLook = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add look")
                }
            }
        }

        if (kind == ActionKind.BRIGHTNESS) {
            Section("Brightness steps") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(10, 25, 50, 75, 100).forEach { v ->
                        FilterChip(
                            selected = v in levels,
                            onClick = {
                                val next = if (v in levels) levels - v else levels + v
                                if (next.isNotEmpty()) levels = next.sorted()
                            },
                            label = { Text("$v%") },
                        )
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                enabled = canSave,
                onClick = {
                    vm.saveSlot(index, build())
                    onClose()
                },
            ) { Text("Save") }
            OutlinedButton(
                enabled = canSave,
                onClick = {
                    vm.saveSlot(index, build())
                    vm.tryTile(index)
                },
            ) { Text("Save and try") }
            TextButton(onClick = onClose) { Text("Cancel") }
        }
    }

    if (pickLook) {
        LookDialog(
            onDismiss = { pickLook = false },
            onAdd = { look ->
                looks = looks + look
                pickLook = false
            },
        )
    }
}
