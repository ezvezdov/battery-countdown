package dev.lowbattery.countdown

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile "Low-battery alerts": shows whether alerts are on and pauses / resumes them
 * with one tap (e.g. for the night, or when the charger is about to be plugged in anyway).
 * A long press opens the app's settings (QS_TILE_PREFERENCES on SettingsActivity).
 */
class BatteryTile : TileService() {
    override fun onStartListening() = update()

    override fun onClick() {
        setPaused(this, !paused(this))
        update()
    }

    private fun update() {
        val t = qsTile ?: return
        val on = !paused(this)
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = getString(R.string.tile_label)
        t.subtitle = getString(if (on) R.string.tile_on else R.string.tile_paused)
        t.icon = Icon.createWithResource(this, R.drawable.ic_stat_countdown)
        t.updateTile()
    }

    companion object {
        const val PREF_PAUSED = "alertsPaused"

        @JvmStatic
        fun paused(c: Context) = Monitor.prefs(c).getBoolean(PREF_PAUSED, false)

        /** Pause or resume all low-battery alerts; also stops an alert that is showing right now. */
        @JvmStatic
        fun setPaused(c: Context, paused: Boolean) {
            Monitor.prefs(c).edit().putBoolean(PREF_PAUSED, paused).apply()
            if (paused) WatchService.instance?.stopForPause()
            Monitor.check(c, true) // resuming at 3% alerts right away
            requestListeningState(c, ComponentName(c, BatteryTile::class.java)) // refresh the tile
        }
    }
}
