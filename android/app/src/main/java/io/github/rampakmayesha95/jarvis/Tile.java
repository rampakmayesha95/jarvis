package io.github.rampakmayesha95.jarvis;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;

/** The button in the quick panel that turns Hey Jarvis on and off. */
public class Tile extends TileService {
    @Override public void onStartListening() { android.service.quicksettings.Tile t = getQsTile(); if (t == null) return; boolean on = JarvisService.on != null; t.setState(on ? android.service.quicksettings.Tile.STATE_ACTIVE : android.service.quicksettings.Tile.STATE_INACTIVE); if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(on ? "Listening" : "Off"); t.updateTile(); }
    @Override @SuppressWarnings("deprecation") public void onClick() {
        Intent i = new Intent(this, Gate.class).setAction(Gate.SWITCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)); else startActivityAndCollapse(i);
    }
    static void fresh(android.content.Context c) { try { requestListeningState(c, new android.content.ComponentName(c, Tile.class)); } catch (RuntimeException ignored) { } } // the button may not be in the panel
}
