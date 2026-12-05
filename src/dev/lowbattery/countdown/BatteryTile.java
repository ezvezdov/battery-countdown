package dev.lowbattery.countdown;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Quick Settings tile "Low-battery alerts": shows whether alerts are on and pauses / resumes them
 * with one tap (e.g. for the night, or when the charger is about to be plugged in anyway).
 * A long press opens the app's settings (QS_TILE_PREFERENCES on SettingsActivity).
 */
public class BatteryTile extends TileService {
    static final String PREF_PAUSED = "alertsPaused";

    static boolean paused(Context c) { return Monitor.prefs(c).getBoolean(PREF_PAUSED, false); }

    /** Pause or resume all low-battery alerts; also stops an alert that is showing right now. */
    static void setPaused(Context c, boolean paused) {
        Monitor.prefs(c).edit().putBoolean(PREF_PAUSED, paused).apply();
        WatchService s = WatchService.instance;
        if (paused && s != null) s.stopForPause();
        Monitor.check(c, true); // resuming at 3% alerts right away
        requestListeningState(c, new ComponentName(c, BatteryTile.class)); // refresh the tile
    }

    @Override
    public void onStartListening() {
        update();
    }

    @Override
    public void onClick() {
        setPaused(this, !paused(this));
        update();
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = !paused(this);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel(getString(R.string.tile_label));
        if (Build.VERSION.SDK_INT >= 29) {
            t.setSubtitle(getString(on ? R.string.tile_on : R.string.tile_paused));
        }
        t.setIcon(Icon.createWithResource(this, R.drawable.ic_stat_countdown));
        t.updateTile();
    }
}
