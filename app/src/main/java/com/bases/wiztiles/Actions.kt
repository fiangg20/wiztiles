package com.bases.wiztiles

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject

/** Process-wide scope so a tap still finishes if the tile service is torn down. */
object Bg {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

object Actions {
    private class Plan(
        val on: Boolean,
        val sub: String?,
        val params: (WizDevice) -> JSONObject,
    )

    private fun targetsFor(ctx: Context, slot: TileSlot): List<WizDevice> {
        val all = Store.devices(ctx)
        return if (slot.targets.isEmpty()) all else all.filter { it.id in slot.targets }
    }

    private suspend fun pilots(
        ctx: Context,
        targets: List<WizDevice>,
        attempts: Int,
    ): List<DeviceState?> = coroutineScope {
        targets.map { d -> async { WizClient.getPilot(ctx, d.ip, attempts) } }.awaitAll()
    }

    /** Reads the lights behind a tile and works out what the tile should show. */
    suspend fun status(ctx: Context, index: Int): Outcome {
        val slot = Store.slots(ctx).getOrNull(index) ?: return Outcome(false, null, 0, 0)
        val targets = targetsFor(ctx, slot)
        if (targets.isEmpty()) return Outcome(false, "No devices", 0, 0)

        val reached = pilots(ctx, targets, 1).filterNotNull()
        val out = if (reached.isEmpty()) {
            Outcome(false, "No answer", 0, targets.size)
        } else {
            val firstOn = reached.firstOrNull { it.on }
            val sub = when {
                firstOn == null -> "Off"
                slot.kind == ActionKind.BRIGHTNESS -> firstOn.dimming?.let { "$it%" } ?: "On"
                slot.kind == ActionKind.LOOKS ->
                    slot.looks.firstOrNull { Presets.matches(it, firstOn) }?.name ?: "On"
                else -> "On"
            }
            Outcome(firstOn != null, sub, reached.size, targets.size)
        }
        Store.cache(ctx, index, out.on == true, out.subtitle)
        return out
    }

    /** Runs the tile's action. wasOn is whether the tile looked active when tapped. */
    suspend fun perform(ctx: Context, index: Int, wasOn: Boolean): Outcome {
        val slot = Store.slots(ctx).getOrNull(index) ?: return Outcome(null, null, 0, 0)
        val targets = targetsFor(ctx, slot)
        if (targets.isEmpty()) return Outcome(false, "No devices", 0, 0)

        val plan: Plan = when (slot.kind) {
            ActionKind.TOGGLE -> {
                val want = !wasOn
                Plan(want, if (want) "On" else "Off") { JSONObject().put("state", want) }
            }

            ActionKind.OFF -> Plan(false, "Off") { JSONObject().put("state", false) }

            ActionKind.BRIGHTNESS -> {
                val levels = slot.levels.sorted().ifEmpty { listOf(100) }
                val cur: Int? = if (wasOn) {
                    pilots(ctx, targets, 1).firstOrNull { it?.on == true }?.dimming
                } else {
                    null
                }
                val next = if (cur == null) {
                    levels.first()
                } else {
                    levels.firstOrNull { it > cur } ?: levels.first()
                }
                Plan(true, "$next%") { d ->
                    val p = JSONObject().put("state", true)
                    if (d.kind != DeviceKind.PLUG) p.put("dimming", next)
                    p
                }
            }

            ActionKind.LOOKS -> {
                val looks = slot.looks
                if (looks.isEmpty()) return Outcome(null, "No looks", 0, targets.size)
                val stored = Store.cycle(ctx, index).coerceIn(0, looks.size - 1)
                val idx = if (wasOn) {
                    val st = pilots(ctx, targets, 1).firstOrNull { it?.on == true }
                    val cur = if (st == null) -1 else looks.indexOfFirst { Presets.matches(it, st) }
                    if (cur >= 0) (cur + 1) % looks.size else 0
                } else {
                    stored
                }
                Store.setCycle(ctx, index, idx)
                val look = looks[idx]
                Plan(true, look.name) { d -> Presets.lookParams(d, look) }
            }
        }

        val reached = sendAll(ctx, targets, plan.params)
        val out = if (reached == 0) {
            Outcome(false, "No answer", 0, targets.size)
        } else {
            Outcome(plan.on, plan.sub, reached, targets.size)
        }
        Store.cache(ctx, index, out.on == true, out.subtitle)
        return out
    }

    /** Sends to every target in parallel. If some stay silent, re-finds their IPs once and retries. */
    private suspend fun sendAll(
        ctx: Context,
        targets: List<WizDevice>,
        params: (WizDevice) -> JSONObject,
    ): Int {
        val results = coroutineScope {
            targets.map { d -> async { WizClient.setPilot(ctx, d.ip, params(d)) } }.awaitAll()
        }
        var reached = results.count { it }
        val failed = targets.filterIndexed { i, _ -> !results[i] }
        if (failed.isNotEmpty()) {
            val updated = WizClient.refreshIps(ctx)
            val retry = failed.mapNotNull { f ->
                updated.firstOrNull { it.id == f.id && it.ip != f.ip }
            }
            if (retry.isNotEmpty()) {
                val second = coroutineScope {
                    retry.map { d -> async { WizClient.setPilot(ctx, d.ip, params(d)) } }.awaitAll()
                }
                reached += second.count { it }
            }
        }
        return reached
    }
}
