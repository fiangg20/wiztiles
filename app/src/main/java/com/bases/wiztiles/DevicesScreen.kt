package com.bases.wiztiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun DevicesScreen(vm: AppViewModel, padding: PaddingValues) {
    var editing by remember { mutableStateOf<WizDevice?>(null) }
    var adding by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refreshStates() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = padding.calculateTopPadding() + 24.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Devices", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "WiZ lights on your Wi-Fi",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 12.dp),
                ) {
                    Button(onClick = { vm.scan() }, enabled = !vm.scanning) { Text("Find devices") }
                    OutlinedButton(onClick = { adding = true }) { Text("Add by IP") }
                }
                if (vm.scanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                }
            }
        }

        if (vm.devices.isEmpty()) {
            item {
                Tonal {
                    Text("No devices yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Connect your phone to the same Wi-Fi as your lights, then tap Find devices. " +
                            "If nothing shows up, open the WiZ app and set Security to Allow all controls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(vm.devices, key = { it.id }) { d ->
            DeviceCard(
                d = d,
                state = vm.states[d.id],
                known = vm.states.containsKey(d.id),
                onPower = { vm.setPower(d, it) },
                onBrightness = { vm.setBrightness(d, it) },
                onEdit = { editing = d },
            )
        }
    }

    val e = editing
    if (e != null) {
        EditDialog(
            d = e,
            onDismiss = { editing = null },
            onSave = { name ->
                vm.rename(e.id, name)
                editing = null
            },
            onRemove = {
                vm.remove(e.id)
                editing = null
            },
        )
    }

    if (adding) {
        AddDialog(
            onDismiss = { adding = false },
            onAdd = { ip, name ->
                vm.addByIp(ip, name)
                adding = false
            },
        )
    }
}

@Composable
private fun DeviceCard(
    d: WizDevice,
    state: DeviceState?,
    known: Boolean,
    onPower: (Boolean) -> Unit,
    onBrightness: (Int) -> Unit,
    onEdit: () -> Unit,
) {
    val on = state?.on == true
    val status = when {
        !known -> "Checking"
        state == null -> "No answer"
        state.on -> "On"
        else -> "Off"
    }
    Tonal {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_bulb),
                contentDescription = null,
                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(d.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${d.ip} · ${kindLabel(d.kind)} · $status",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit device")
            }
            Switch(checked = on, onCheckedChange = onPower)
        }
        if (state != null && d.kind != DeviceKind.PLUG) {
            var dim by remember(state.dimming) {
                mutableFloatStateOf((state.dimming ?: 100).toFloat().coerceIn(10f, 100f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Brightness ${dim.roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = dim,
                onValueChange = { dim = it },
                onValueChangeFinished = { onBrightness(dim.roundToInt()) },
                valueRange = 10f..100f,
            )
        }
    }
}

@Composable
private fun EditDialog(
    d: WizDevice,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var name by remember(d.id) { mutableStateOf(d.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                Text(
                    "${d.ip} · ${d.mac}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim().ifBlank { d.name }) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun AddDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    var ip by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    val valid = Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(ip.trim())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add by IP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("IP address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(ip.trim(), name) }, enabled = valid) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
