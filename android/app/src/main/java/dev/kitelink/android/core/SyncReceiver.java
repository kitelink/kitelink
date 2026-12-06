package dev.kitelink.android.core;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import dev.kitelink.android.KiteApp;

public final class SyncReceiver extends BroadcastReceiver {
    public static final String ACTION_IMPORT_SYNC = "dev.kitelink.android.ACTION_IMPORT_SYNC";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && ACTION_IMPORT_SYNC.equals(intent.getAction())) {
            KiteApp.get().getController().importExternalSyncAsync();
        }
    }
}
