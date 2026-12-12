package com.bases.wiztiles

import android.content.Context
import android.graphics.Color as AndroidColor
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

enum class DeviceKind { RGB, TUNABLE, DIMMABLE, PLUG, UNKNOWN }

data class WizDevice(
    val id: String,
    val name: String,
    val ip: String,
    val mac: String,
    val kind: DeviceKind,
)

data class DeviceState(
    val on: Boolean,
    val dimming: Int?,
    val temp: Int?,
    val sceneId: Int?,
    val r: Int?,
    val g: Int?,
    val b: Int?,
)

enum class LookMode { TEMP, COLOR, SCENE }

/** One thing a tile can do to a light. dimming = 0 means "leave brightness alone". */
data class Look(
    val name: String,
    val mode: LookMode,
    val temp: Int = 2700,
    val color: Int = 0xFFFFFF,
    val sceneId: Int = 0,
    val dimming: Int = 0,
)

enum class ActionKind { TOGGLE, LOOKS, BRIGHTNESS, OFF }

data class TileSlot(
    val label: String,
    val icon: String,
    val kind: ActionKind,
    val targets: List<String>,
    val looks: List<Look>,
    val levels: List<Int>,
)

data class Outcome(
    val on: Boolean?,
    val subtitle: String?,
    val reached: Int,
    val total: Int,
)

data class Scanned(val ip: String, val mac: String, val module: String?)

inline fun <reified T : Enum<T>> enumOr(value: String?, default: T): T =
    try {
        enumValueOf<T>(value ?: "")
    } catch (e: IllegalArgumentException) {
        default
    }

fun kindFromModule(module: String?): DeviceKind {
    val m = module?.uppercase() ?: return DeviceKind.UNKNOWN
    return when {
        m.contains("SOCKET") || m.contains("PLUG") || m.contains("SHPLG") -> DeviceKind.PLUG
        m.contains("RGB") -> DeviceKind.RGB
        m.contains("TW") -> DeviceKind.TUNABLE
        m.contains("DW") -> DeviceKind.DIMMABLE
        else -> DeviceKind.UNKNOWN
    }
}

object Presets {
    val scenes: List<Pair<Int, String>> = listOf(
        1 to "Ocean", 2 to "Romance", 3 to "Sunset", 4 to "Party", 5 to "Fireplace",
        6 to "Cozy", 7 to "Forest", 8 to "Pastel colors", 9 to "Wake up", 10 to "Bedtime",
        11 to "Warm white", 12 to "Daylight", 13 to "Cool white", 14 to "Night light",
        15 to "Focus", 16 to "Relax", 17 to "True colors", 18 to "TV time",
        19 to "Plantgrowth", 20 to "Spring", 21 to "Summer", 22 to "Fall",
        23 to "Deep dive", 24 to "Jungle", 25 to "Mojito", 26 to "Club",
        27 to "Christmas", 28 to "Halloween", 29 to "Candlelight", 30 to "Golden white",
        31 to "Pulse", 32 to "Steampunk",
    )

    val tileIcons: List<String> = listOf("bulb", "moon", "sun", "drop", "sparkle", "home")

    fun sceneName(id: Int): String = scenes.firstOrNull { it.first == id }?.second ?: "Scene $id"

    /** Fully saturated colour for a hue in degrees, as 0xRRGGBB. */
    fun hueRgb(hue: Float): Int = AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)) and 0xFFFFFF

    fun defaultSlots(): List<TileSlot> = listOf(
        TileSlot(
            label = "Lights",
            icon = "bulb",
            kind = ActionKind.TOGGLE,
            targets = emptyList(),
            looks = emptyList(),
            levels = listOf(25, 50, 75, 100),
        ),
        TileSlot(
            label = "Brightness",
            icon = "sun",
            kind = ActionKind.BRIGHTNESS,
            targets = emptyList(),
            looks = emptyList(),
            levels = listOf(25, 50, 75, 100),
        ),
        TileSlot(
            label = "White tone",
            icon = "home",
            kind = ActionKind.LOOKS,
            targets = emptyList(),
            looks = listOf(
                Look("Warm", LookMode.TEMP, temp = 2700, dimming = 60),
                Look("Neutral", LookMode.TEMP, temp = 4000, dimming = 80),
                Look("Daylight", LookMode.TEMP, temp = 6000, dimming = 100),
            ),
            levels = listOf(25, 50, 75, 100),
        ),
        TileSlot(
            label = "Night light",
            icon = "moon",
            kind = ActionKind.LOOKS,
            targets = emptyList(),
            looks = listOf(Look("Night light", LookMode.TEMP, temp = 2200, dimming = 10)),
            levels = listOf(25, 50, 75, 100),
        ),
        TileSlot(
            label = "Scenes",
            icon = "sparkle",
            kind = ActionKind.LOOKS,
            targets = emptyList(),
            looks = listOf(
                Look("Cozy", LookMode.SCENE, sceneId = 6),
                Look("Relax", LookMode.SCENE, sceneId = 16),
                Look("TV time", LookMode.SCENE, sceneId = 18),
            ),
            levels = listOf(25, 50, 75, 100),
        ),
        TileSlot(
            label = "Colors",
            icon = "drop",
            kind = ActionKind.LOOKS,
            targets = emptyList(),
            looks = listOf(
                Look("Blue", LookMode.COLOR, color = hueRgb(220f), dimming = 60),
                Look("Green", LookMode.COLOR, color = hueRgb(140f), dimming = 60),
                Look("Purple", LookMode.COLOR, color = hueRgb(275f), dimming = 60),
                Look("Pink", LookMode.COLOR, color = hueRgb(320f), dimming = 60),
            ),
            levels = listOf(25, 50, 75, 100),
        ),
    )

    /** Builds the setPilot params for one look, trimmed to what the device can do. */
    fun lookParams(d: WizDevice, look: Look): JSONObject {
        val p = JSONObject().put("state", true)
        if (d.kind == DeviceKind.PLUG) return p
        when (look.mode) {
            LookMode.TEMP -> {
                if (d.kind != DeviceKind.DIMMABLE) p.put("temp", look.temp.coerceIn(2200, 6500))
            }
            LookMode.COLOR -> {
                if (d.kind == DeviceKind.RGB || d.kind == DeviceKind.UNKNOWN) {
                    p.put("r", (look.color shr 16) and 255)
                    p.put("g", (look.color shr 8) and 255)
                    p.put("b", look.color and 255)
                }
            }
            LookMode.SCENE -> {
                if (look.sceneId > 0) p.put("sceneId", look.sceneId)
            }
        }
        if (look.dimming > 0) p.put("dimming", look.dimming.coerceIn(10, 100))
        return p
    }

    /** True when a device's reported state looks like this look. */
    fun matches(look: Look, s: DeviceState): Boolean = when (look.mode) {
        LookMode.SCENE -> s.sceneId == look.sceneId
        LookMode.TEMP ->
            (s.sceneId == null || s.sceneId == 0) && s.temp != null && abs(s.temp - look.temp) <= 60
        LookMode.COLOR ->
            s.r != null && s.g != null && s.b != null &&
                abs(s.r - ((look.color shr 16) and 255)) <= 12 &&
                abs(s.g - ((look.color shr 8) and 255)) <= 12 &&
                abs(s.b - (look.color and 255)) <= 12
    }
}

// ---------- JSON helpers ----------

private fun JSONArray?.strings(): List<String> {
    if (this == null) return emptyList()
    return (0 until length()).map { getString(it) }
}

private fun JSONArray?.ints(): List<Int> {
    if (this == null) return emptyList()
    return (0 until length()).map { getInt(it) }
}

private fun WizDevice.toJson(): JSONObject = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("ip", ip)
    .put("mac", mac)
    .put("kind", kind.name)

private fun deviceFrom(o: JSONObject): WizDevice = WizDevice(
    id = o.optString("id"),
    name = o.optString("name", "Wiz light"),
    ip = o.optString("ip"),
    mac = o.optString("mac"),
    kind = enumOr(o.optString("kind"), DeviceKind.UNKNOWN),
)

private fun Look.toJson(): JSONObject = JSONObject()
    .put("name", name)
    .put("mode", mode.name)
    .put("temp", temp)
    .put("color", color)
    .put("scene", sceneId)
    .put("dim", dimming)

private fun lookFrom(o: JSONObject): Look = Look(
    name = o.optString("name", "Look"),
    mode = enumOr(o.optString("mode"), LookMode.TEMP),
    temp = o.optInt("temp", 2700),
    color = o.optInt("color", 0xFFFFFF),
    sceneId = o.optInt("scene", 0),
    dimming = o.optInt("dim", 0),
)

private fun TileSlot.toJson(): JSONObject {
    val t = JSONArray()
    targets.forEach { t.put(it) }
    val l = JSONArray()
    looks.forEach { l.put(it.toJson()) }
    val v = JSONArray()
    levels.forEach { v.put(it) }
    return JSONObject()
        .put("label", label)
        .put("icon", icon)
        .put("kind", kind.name)
        .put("targets", t)
        .put("looks", l)
        .put("levels", v)
}

private fun slotFrom(o: JSONObject): TileSlot {
    val lookArr = o.optJSONArray("looks")
    val looks = if (lookArr == null) {
        emptyList()
    } else {
        (0 until lookArr.length()).map { lookFrom(lookArr.getJSONObject(it)) }
    }
    val levels = o.optJSONArray("levels").ints()
    return TileSlot(
        label = o.optString("label", "Wiz"),
        icon = o.optString("icon", "bulb"),
        kind = enumOr(o.optString("kind"), ActionKind.TOGGLE),
        targets = o.optJSONArray("targets").strings(),
        looks = looks,
        levels = if (levels.isEmpty()) listOf(25, 50, 75, 100) else levels,
    )
}

// ---------- Storage ----------

object Store {
    private fun p(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("wiz_tiles", Context.MODE_PRIVATE)

    @Synchronized
    fun devices(ctx: Context): List<WizDevice> {
        val raw = p(ctx).getString("devices", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { deviceFrom(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveDevices(ctx: Context, list: List<WizDevice>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        p(ctx).edit().putString("devices", arr.toString()).apply()
    }

    @Synchronized
    fun slots(ctx: Context): List<TileSlot> {
        val defaults = Presets.defaultSlots()
        val raw = p(ctx).getString("slots", null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).map { slotFrom(arr.getJSONObject(it)) }
            parsed + defaults.drop(parsed.size)
        } catch (e: Exception) {
            defaults
        }
    }

    @Synchronized
    fun saveSlots(ctx: Context, list: List<TileSlot>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        p(ctx).edit().putString("slots", arr.toString()).apply()
    }

    fun cycle(ctx: Context, index: Int): Int = p(ctx).getInt("cycle_$index", 0)

    fun setCycle(ctx: Context, index: Int, value: Int) {
        p(ctx).edit().putInt("cycle_$index", value).apply()
    }

    fun cache(ctx: Context, index: Int, on: Boolean, subtitle: String?) {
        p(ctx).edit()
            .putBoolean("on_$index", on)
            .putString("sub_$index", subtitle ?: "")
            .apply()
    }

    fun cachedOn(ctx: Context, index: Int): Boolean = p(ctx).getBoolean("on_$index", false)

    fun cachedSub(ctx: Context, index: Int): String = p(ctx).getString("sub_$index", "") ?: ""

    /** Adds new devices and refreshes the IP of known ones. Returns how many were new. */
    @Synchronized
    fun upsert(ctx: Context, scanned: List<Scanned>): Int {
        val list = devices(ctx).toMutableList()
        var added = 0
        for (s in scanned) {
            val kind = kindFromModule(s.module)
            val i = list.indexOfFirst { it.mac == s.mac }
            if (i >= 0) {
                val old = list[i]
                list[i] = old.copy(ip = s.ip, kind = if (s.module != null) kind else old.kind)
            } else {
                list.add(WizDevice(id = s.mac, name = defaultName(kind, list), ip = s.ip, mac = s.mac, kind = kind))
                added++
            }
        }
        saveDevices(ctx, list)
        return added
    }

    private fun defaultName(kind: DeviceKind, existing: List<WizDevice>): String {
        val base = when (kind) {
            DeviceKind.RGB -> "Color bulb"
            DeviceKind.PLUG -> "Smart plug"
            else -> "Wiz light"
        }
        val n = existing.count { it.name.startsWith(base) }
        return if (n == 0) base else "$base ${n + 1}"
    }
}
