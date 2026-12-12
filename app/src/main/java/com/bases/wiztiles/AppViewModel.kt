package com.bases.wiztiles

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context get() = getApplication<Application>().applicationContext

    var devices by mutableStateOf(Store.devices(app))
    var slots by mutableStateOf(Store.slots(app))
    var states by mutableStateOf<Map<String, DeviceState?>>(emptyMap())
    var scanning by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)

    private fun putState(id: String, s: DeviceState?) {
        val m = states.toMutableMap()
        m[id] = s
        states = m
    }

    fun refreshStates() {
        val list = devices
        viewModelScope.launch {
            val results = coroutineScope {
                list.map { d -> async { d.id to WizClient.getPilot(ctx, d.ip, 2) } }.awaitAll()
            }
            states = results.toMap()
        }
    }

    fun scan() {
        if (scanning) return
        scanning = true
        viewModelScope.launch {
            val found = WizClient.scan(ctx)
            val added = Store.upsert(ctx, found)
            devices = Store.devices(ctx)
            scanning = false
            message = when {
                found.isEmpty() ->
                    "No lights answered. Check you are on the same Wi-Fi and that the WiZ app allows all controls."
                added == 0 -> "Found ${found.size}, all already added"
                else -> "Added $added new device" + if (added == 1) "" else "s"
            }
            refreshStates()
        }
    }

    fun addByIp(ip: String, name: String) {
        viewModelScope.launch {
            val info = WizClient.systemInfo(ctx, ip)
            if (info == null) {
                message = "No answer from $ip. Check the address and that the WiZ app allows all controls."
                return@launch
            }
            Store.upsert(ctx, listOf(Scanned(ip, info.mac, info.module.takeIf { it.isNotBlank() })))
            if (name.isNotBlank()) {
                Store.saveDevices(
                    ctx,
                    Store.devices(ctx).map { if (it.mac == info.mac) it.copy(name = name.trim()) else it },
                )
            }
            devices = Store.devices(ctx)
            refreshStates()
        }
    }

    fun rename(id: String, name: String) {
        Store.saveDevices(ctx, devices.map { if (it.id == id) it.copy(name = name) else it })
        devices = Store.devices(ctx)
    }

    fun remove(id: String) {
        Store.saveDevices(ctx, devices.filter { it.id != id })
        devices = Store.devices(ctx)
        slots = slots.map { s -> s.copy(targets = s.targets.filter { it != id }) }
        Store.saveSlots(ctx, slots)
    }

    fun setPower(d: WizDevice, on: Boolean) {
        val cur = states[d.id]
        putState(d.id, cur?.copy(on = on) ?: DeviceState(on, null, null, null, null, null, null))
        viewModelScope.launch {
            val ok = WizClient.setPilot(ctx, d.ip, JSONObject().put("state", on))
            if (!ok) message = "No answer from ${d.name}"
        }
    }

    fun setBrightness(d: WizDevice, value: Int) {
        val cur = states[d.id]
        putState(
            d.id,
            cur?.copy(on = true, dimming = value) ?: DeviceState(true, value, null, null, null, null, null),
        )
        viewModelScope.launch {
            val ok = WizClient.setPilot(ctx, d.ip, JSONObject().put("state", true).put("dimming", value))
            if (!ok) message = "No answer from ${d.name}"
        }
    }

    fun saveSlot(index: Int, slot: TileSlot) {
        val list = slots.toMutableList()
        list[index] = slot
        slots = list
        Store.saveSlots(ctx, list)
    }

    /** Runs a tile's action from inside the app, so you can test it without the control center. */
    fun tryTile(index: Int) {
        viewModelScope.launch {
            val st = Actions.status(ctx, index)
            val out = Actions.perform(ctx, index, st.on == true)
            message = when {
                out.total == 0 -> "Add a device first"
                out.reached == 0 -> "No answer from your lights"
                else -> "Sent to ${out.reached} of ${out.total}" + (out.subtitle?.let { " · $it" } ?: "")
            }
            refreshStates()
        }
    }
}
