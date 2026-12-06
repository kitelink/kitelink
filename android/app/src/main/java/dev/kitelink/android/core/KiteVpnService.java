package dev.kitelink.android.core;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.kitelink.android.KiteApp;
import dev.kitelink.android.R;
import dev.kitelink.android.model.Models;
import dev.kitelink.android.ui.MainActivity;
import dev.kitelink.android.util.NodeName;
import hev.htproxy.TProxyService;

/**
 * Android VpnService hosting mihomo with a native gVisor TUN fd (fd=3).
 * Excludes KiteLink's own UID from VPN routing so mihomo's outbound sockets never loop.
 */
public final class KiteVpnService extends VpnService {
    private static final String TAG = "KiteVpnService";

    public static final String ACTION_START = "dev.kitelink.android.VPN_START";
    public static final String ACTION_STOP = "dev.kitelink.android.VPN_STOP";
    public static final String ACTION_RESTART = "dev.kitelink.android.VPN_RESTART";

    private static final String CHANNEL_ID = "kitelink_vpn_status";
    private static final int NOTIF_ID = 1042;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile ParcelFileDescriptor tunPfd;
    private volatile int mihomoPid = -1;
    private volatile boolean running = false;

    private static volatile KiteVpnService instance;

    public static boolean isServiceRunning() {
        KiteVpnService s = instance;
        return s != null && s.running && s.mihomoPid > 0 && NativeCore.nativeIsProcessAlive(s.mihomoPid);
    }

    public static void updateNotificationMeta(String title, String subtitle) {
        KiteVpnService s = instance;
        if (s != null && s.running) {
            s.postNotification(title, subtitle);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action)) {
            worker.execute(this::stopInternal);
            return START_NOT_STICKY;
        }
        startForegroundSafe(buildNotification("KiteLink", "Starting core…"));
        if (ACTION_RESTART.equals(action)) {
            worker.execute(() -> {
                teardownCoreOnly();
                startInternal();
            });
        } else {
            worker.execute(() -> {
                if (running && mihomoPid > 0 && NativeCore.nativeIsProcessAlive(mihomoPid)) {
                    KiteApp.get().getController().onVpnStateChanged("running", null);
                    return;
                }
                teardownCoreOnly();
                startInternal();
            });
        }
        return START_STICKY;
    }

    @Override
    public void onRevoke() {
        Log.i(TAG, "VPN permission revoked by system");
        worker.execute(this::stopInternal);
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        teardownCoreOnly();
        instance = null;
        worker.shutdownNow();
        super.onDestroy();
    }

    private void startInternal() {
        KiteController ctrl = KiteApp.get().getController();
        KiteStore store = KiteApp.get().getStore();
        ctrl.onVpnStateChanged("starting", null);

        try {
            Models.AppSettings settings = store.loadSettings();
            List<Models.ProfileMeta> profiles = store.loadProfiles();
            Models.ProfileMeta prof = findActiveProfile(settings, profiles);
            if (prof == null) {
                throw new IllegalStateException("No profile available. Add a subscription first.");
            }
            if (!prof.id.equals(settings.activeProfileID)) {
                settings.activeProfileID = prof.id;
                store.saveSettings(settings);
            }

            String profileYaml = store.readProfileYaml(prof.id);
            if (profileYaml == null || profileYaml.trim().isEmpty()) {
                throw new IllegalStateException("Profile YAML is missing; update the profile.");
            }

            String secret = store.getOrCreateSecret();
            String globalOv = store.readOverride("global");
            String profOv = store.readOverride(prof.id);
            Models.TailnetSnapshot tailnetSnap = store.loadTailnetSnapshot();
            if (settings.tailscale.enabled && (settings.tailscale.hostname == null || settings.tailscale.hostname.trim().isEmpty())) {
                settings.tailscale.hostname = KiteController.defaultDeviceHostname();
                store.saveSettings(settings);
            }

            // Validate merged YAML first
            String checkYaml = ConfigBuilder.buildRuntimeConfig(
                    profileYaml, globalOv, profOv, settings.core, settings.tailscale, tailnetSnap, secret, false);
            File checkFile = new File(store.getCoreDir(), "config.check.yaml");
            KiteStore.atomicWrite(checkFile, checkYaml);
            try {
                String checkErr = NativeCore.nativeCheckConfig(
                        store.getMihomoBinaryPath(),
                        store.getCoreDir().getAbsolutePath(),
                        checkFile.getAbsolutePath());
                if (checkErr != null && !checkErr.trim().isEmpty()) {
                    throw new IllegalStateException(cleanMihomoError(checkErr));
                }
            } finally {
                checkFile.delete();
            }

            // Write runtime config (mihomo runs mixed-port + DNS + sniffer + optional tsnet; hev-socks5-tunnel bridges TUN fd)
            String runtimeYaml = ConfigBuilder.buildRuntimeConfig(
                    profileYaml, globalOv, profOv, settings.core, settings.tailscale, tailnetSnap, secret, false);
            KiteStore.atomicWrite(store.getRuntimeConfigFile(), runtimeYaml);

            // Spawn mihomo first so 127.0.0.1:mixedPort is ready before TUN traffic flows
            int pid = NativeCore.nativeSpawnMihomo(
                    store.getMihomoBinaryPath(),
                    store.getCoreDir().getAbsolutePath(),
                    store.getRuntimeConfigFile().getAbsolutePath(),
                    -1,
                    store.getCoreLogFile().getAbsolutePath());

            if (pid <= 0) {
                throw new IllegalStateException("Failed to spawn mihomo core process.");
            }
            this.mihomoPid = pid;

            // Wait for mihomo external controller to come online
            ClashApi api = new ClashApi(settings.core.controllerPort, secret);
            boolean ready = false;
            for (int i = 0; i < 45; i++) {
                if (!NativeCore.nativeIsProcessAlive(pid)) {
                    break;
                }
                if (api.ping()) {
                    ready = true;
                    break;
                }
                Thread.sleep(150);
            }

            if (!ready) {
                String tail = lastLogLine(store);
                throw new IllegalStateException(tail.isEmpty() ? "mihomo did not respond in time." : tail);
            }

            // Replay saved node selections for this profile
            if (prof.selections != null) {
                for (Map.Entry<String, String> e : prof.selections.entrySet()) {
                    try {
                        api.select(e.getKey(), e.getValue());
                    } catch (Exception ignored) {}
                }
            }

            // Establish Android TUN interface
            final int mtu = 8500;
            Builder b = new Builder();
            b.setSession("KiteLink");
            b.setMtu(mtu);
            b.addAddress(ConfigBuilder.TUN_IPV4_ADDR, 30);
            b.addRoute("0.0.0.0", 0);
            b.addDnsServer(ConfigBuilder.TUN_IPV4_DNS);
            if (settings.core.ipv6) {
                b.addAddress(ConfigBuilder.TUN_IPV6_ADDR, 126);
                b.addRoute("::", 0);
                b.addDnsServer(ConfigBuilder.TUN_IPV6_DNS);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                b.setMetered(false);
            }

            // Exclude KiteLink itself so mihomo sockets go directly out over Wi-Fi / Cellular
            try {
                b.addDisallowedApplication(getPackageName());
            } catch (PackageManager.NameNotFoundException ignored) {}

            // Exclude user-configured bypass apps
            if (settings.bypassApps != null) {
                for (String pkg : settings.bypassApps) {
                    if (pkg == null || pkg.trim().isEmpty()) continue;
                    try {
                        b.addDisallowedApplication(pkg.trim());
                    } catch (PackageManager.NameNotFoundException ignored) {}
                }
            }

            ParcelFileDescriptor pfd = b.establish();
            if (pfd == null) {
                throw new IllegalStateException("VPN permission not granted or revoked.");
            }
            this.tunPfd = pfd;

            // Write hev-socks5-tunnel config with mapdns (passes real domain names to mihomo via SOCKS5)
            StringBuilder tproxyCfg = new StringBuilder();
            tproxyCfg.append("tunnel:\n");
            tproxyCfg.append("  mtu: ").append(mtu).append("\n");
            tproxyCfg.append("  ipv4: ").append(ConfigBuilder.TUN_IPV4_ADDR).append("\n");
            if (settings.core.ipv6) {
                tproxyCfg.append("  ipv6: '").append(ConfigBuilder.TUN_IPV6_ADDR).append("'\n");
            }
            tproxyCfg.append("socks5:\n");
            tproxyCfg.append("  port: ").append(settings.core.mixedPort).append("\n");
            tproxyCfg.append("  address: 127.0.0.1\n");
            tproxyCfg.append("  udp: 'udp'\n");
            tproxyCfg.append("mapdns:\n");
            tproxyCfg.append("  address: ").append(ConfigBuilder.TUN_IPV4_DNS).append("\n");
            tproxyCfg.append("  port: 53\n");
            tproxyCfg.append("  network: 198.18.0.0\n");
            tproxyCfg.append("  netmask: 255.254.0.0\n");
            tproxyCfg.append("  cache-size: 10000\n");
            tproxyCfg.append("misc:\n");
            tproxyCfg.append("  task-stack-size: 81920\n");
            tproxyCfg.append("  tcp-buffer-size: 65536\n");
            tproxyCfg.append("  connect-timeout: 5000\n");
            tproxyCfg.append("  read-write-timeout: 60000\n");
            tproxyCfg.append("  log-level: warn\n");

            File tproxyFile = new File(store.getCoreDir(), "tproxy.yaml");
            KiteStore.atomicWrite(tproxyFile, tproxyCfg.toString());

            boolean started = TProxyService.TProxyStartService(tproxyFile.getAbsolutePath(), pfd.getFd());
            if (!started) {
                throw new IllegalStateException("Failed to start TUN socks5 tunnel.");
            }
            Log.i(TAG, "Started hev-socks5-tunnel on tunFd=" + pfd.getFd() + " -> 127.0.0.1:" + settings.core.mixedPort);

            this.running = true;
            settings.systemProxy = true;
            store.saveSettings(settings);

            String activeDisplay = prof.name;
            try {
                Map<String, Models.ProxyItem> proxies = api.proxies();
                List<Models.ProxyItem> groups = ClashApi.computeOrderedGroups(proxies);
                if (!groups.isEmpty() && !groups.get(0).now.isEmpty()) {
                    activeDisplay = NodeName.parse(groups.get(0).now).display;
                }
            } catch (Exception ignored) {}

            postNotification("KiteLink · " + capitalize(settings.core.mode), activeDisplay);
            ctrl.onVpnStateChanged("running", null);
            KiteTileService.requestTileSync(this);

            // Wake up embedded mihomo tsnet immediately if Tailscale is enabled
            if (settings.tailscale.enabled) {
                ctrl.kickTailscaleStartupAsync();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to start KiteVpnService", e);
            teardownCoreOnly();
            ctrl.onVpnStateChanged("failed", e.getMessage());
            KiteTileService.requestTileSync(this);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private void teardownCoreOnly() {
        running = false;
        try {
            if (TProxyService.TProxyIsRunning()) {
                TProxyService.TProxyStopService();
            }
        } catch (Throwable ignored) {}
        ParcelFileDescriptor pfd = tunPfd;
        tunPfd = null;
        if (pfd != null) {
            try { pfd.close(); } catch (Throwable ignored) {}
        }
        int pid = mihomoPid;
        mihomoPid = -1;
        if (pid > 0) {
            try { NativeCore.nativeStopProcess(pid); } catch (Throwable ignored) {}
        }
    }

    private void stopInternal() {
        teardownCoreOnly();
        KiteStore store = KiteApp.get().getStore();
        Models.AppSettings s = store.loadSettings();
        if (s.systemProxy) {
            s.systemProxy = false;
            store.saveSettings(s);
        }
        KiteApp.get().getController().onVpnStateChanged("stopped", null);
        KiteTileService.requestTileSync(this);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void createNotificationChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "KiteLink VPN", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Active proxy tunnel status and live speeds");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private void startForegroundSafe(Notification notif) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }
    }

    private void postNotification(String title, String subtitle) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.notify(NOTIF_ID, buildNotification(title, subtitle));
        }
    }

    private Notification buildNotification(String title, String subtitle) {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(
                this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, KiteVpnService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
                this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_kite_tile)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentPi)
                .addAction(new Notification.Action.Builder(null, "Disconnect", stopPi).build())
                .build();
    }

    private static Models.ProfileMeta findActiveProfile(Models.AppSettings settings, List<Models.ProfileMeta> profiles) {
        if (profiles.isEmpty()) return null;
        for (Models.ProfileMeta p : profiles) {
            if (p.id.equals(settings.activeProfileID)) return p;
        }
        return profiles.get(0);
    }

    private static String cleanMihomoError(String raw) {
        String[] lines = raw.trim().split("\\r?\\n");
        String last = lines.length > 0 ? lines[lines.length - 1].trim() : raw.trim();
        last = last.replaceFirst("time=\"[^\"]*\"\\s+level=\\w+\\s+msg=", "");
        return last.replaceAll("^\"|\"$", "").trim();
    }

    private static String lastLogLine(KiteStore store) {
        List<Models.LogEntry> logs = store.readRecentLogs(10);
        if (logs.isEmpty()) return "";
        return logs.get(logs.size() - 1).payload;
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
