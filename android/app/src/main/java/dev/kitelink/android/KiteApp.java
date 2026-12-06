package dev.kitelink.android;

import android.app.Application;

import dev.kitelink.android.core.KiteController;
import dev.kitelink.android.core.KiteStore;

public final class KiteApp extends Application {
    private static KiteApp instance;
    private KiteStore store;
    private KiteController controller;

    public static KiteApp get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        store = new KiteStore(this);
        store.ingestExternalSyncIfPresent();
        controller = new KiteController(this, store);
    }

    public KiteStore getStore() {
        return store;
    }

    public KiteController getController() {
        return controller;
    }
}
