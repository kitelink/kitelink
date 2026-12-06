package dev.kitelink.android.core;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import dev.kitelink.android.KiteApp;
import dev.kitelink.android.ui.MainActivity;

/**
 * Native Pixel Quick Settings Tile for 1-tap KiteLink VPN toggle.
 */
public final class KiteTileService extends TileService {

    public static void requestTileSync(Context context) {
        try {
            requestListeningState(context, new ComponentName(context, KiteTileService.class));
        } catch (Throwable ignored) {}
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (KiteVpnService.isServiceRunning()) {
            Intent stop = new Intent(this, KiteVpnService.class);
            stop.setAction(KiteVpnService.ACTION_STOP);
            startService(stop);
            updateTileState(Tile.STATE_INACTIVE, "Stopping…");
            return;
        }
        Intent prep = VpnService.prepare(this);
        if (prep != null) {
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            open.putExtra(MainActivity.EXTRA_AUTO_START_VPN, true);
            if (Build.VERSION.SDK_INT >= 34) {
                PendingIntent pi = PendingIntent.getActivity(
                        this, 200, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                startActivityAndCollapse(pi);
            } else {
                startActivityAndCollapse(open);
            }
            return;
        }
        Intent start = new Intent(this, KiteVpnService.class);
        start.setAction(KiteVpnService.ACTION_START);
        startForegroundService(start);
        updateTileState(Tile.STATE_ACTIVE, "Starting…");
    }

    private void updateTile() {
        boolean running = KiteVpnService.isServiceRunning();
        String sub = "Off";
        try {
            KiteController ctrl = KiteApp.get().getController();
            if (running) {
                sub = ctrl.getStatusLine();
            }
        } catch (Throwable ignored) {}
        updateTileState(running ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE, sub);
    }

    private void updateTileState(int state, String subtitle) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(state);
        tile.setLabel("KiteLink");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(subtitle);
        }
        tile.updateTile();
    }
}
