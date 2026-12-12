package com.bases.wiztiles

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Base class for the six configurable control center tiles. */
abstract class WizTileService : TileService() {

    abstract val slotIndex: Int

    override fun onTileAdded() {
        super.onTileAdded()
        showCached()
    }

    override fun onStartListening() {
        super.onStartListening()
        showCached()
        val ctx = applicationContext
        val idx = slotIndex
        Bg.scope.launch {
            val out = Actions.status(ctx, idx)
            withContext(Dispatchers.Main) {
                paint(Store.slots(ctx).getOrNull(idx), out.on, out.subtitle)
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val ctx = applicationContext
        val idx = slotIndex
        val slot = Store.slots(ctx).getOrNull(idx) ?: return
        if (Store.devices(ctx).isEmpty()) {
            openApp()
            return
        }
        val wasOn = qsTile?.state == Tile.STATE_ACTIVE
        val optimisticOn = when (slot.kind) {
            ActionKind.TOGGLE -> !wasOn
            ActionKind.OFF -> false
            else -> true
        }
        paint(slot, optimisticOn, "Sending")
        Bg.scope.launch {
            val out = Actions.perform(ctx, idx, wasOn)
            withContext(Dispatchers.Main) {
                paint(Store.slots(ctx).getOrNull(idx), out.on, out.subtitle)
            }
        }
    }

    private fun showCached() {
        val ctx = applicationContext
        val slot = Store.slots(ctx).getOrNull(slotIndex) ?: return
        paint(slot, Store.cachedOn(ctx, slotIndex), Store.cachedSub(ctx, slotIndex))
    }

    private fun paint(slot: TileSlot?, on: Boolean?, subtitle: String?) {
        val tile = qsTile ?: return
        if (slot != null) {
            tile.label = slot.label.ifBlank { "Wiz" }
            tile.icon = Icon.createWithResource(this, iconRes(slot.icon))
        }
        tile.state = if (on == true) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle ?: ""
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pi)
        } else {
            startActivityAndCollapse(intent)
        }
    }
}

class WizTile1 : WizTileService() {
    override val slotIndex: Int = 0
}

class WizTile2 : WizTileService() {
    override val slotIndex: Int = 1
}

class WizTile3 : WizTileService() {
    override val slotIndex: Int = 2
}

class WizTile4 : WizTileService() {
    override val slotIndex: Int = 3
}

class WizTile5 : WizTileService() {
    override val slotIndex: Int = 4
}

class WizTile6 : WizTileService() {
    override val slotIndex: Int = 5
}
