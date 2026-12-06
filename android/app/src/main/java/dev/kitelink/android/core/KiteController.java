package dev.kitelink.android.core;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.kitelink.android.model.Models;
import dev.kitelink.android.util.NodeName;

/**
 * Reactive application controller coordinating KiteStore, ClashApi, and KiteVpnService.
 */
public final class KiteController {
    public interface Listener {
        void onStateChanged();
        default void onNotice(String message, boolean isError) {}
    }

    public interface ResultCallback {
        void onResult(boolean ok, String message);
    }

    private final Context context;
    private final KiteStore store;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newCachedThreadPool();
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

    // State snapshot (read on main thread)
    public Models.AppSettings settings = new Models.AppSettings();
    public List<Models.ProfileMeta> profiles = new ArrayList<>();
    public String coreState = "stopped"; // stopped | starting | running | failed
    public String coreVersion = "";
    public String coreError = "";
    public Map<String, Models.ProxyItem> proxies = new HashMap<>();
    public List<Models.ProxyItem> groups = new ArrayList<>();
    public String selectedGroup = "";
    public final Set<String> testingNames = Collections.synchronizedSet(new HashSet<>());
    public final Set<String> updatingProfileIds = Collections.synchronizedSet(new HashSet<>());
    private final Set<String> autoTestedGroups = Collections.synchronizedSet(new HashSet<>());
    public boolean busy = false;

    public double downRate = 0;
    public double upRate = 0;
    private long lastDownTotal = -1;
    private long lastUpTotal = -1;
    private long lastConnSampleMs = 0;
    public long downloadTotal = 0;
    public long uploadTotal = 0;
    public List<Models.ConnectionItem> connections = new ArrayList<>();
    public List<Models.LogEntry> logLines = new ArrayList<>();

    // Tailscale (embedded mihomo tsnet) state
    public Models.TailnetSnapshot tailnetSnapshot = new Models.TailnetSnapshot();
    public String tailscaleState = "off"; // off | starting | needs_auth | connected | error
    public String tailscaleAuthUrl = "";
    public String tailscaleSelfIp = "";
    public String tailscaleError = "";
    public final Map<String, Integer> peerLatencies = new ConcurrentHashMap<>();
    public final Set<String> pingingPeers = Collections.synchronizedSet(new HashSet<>());

    // AI Models / Magpie gateway state
    public String magpieState = "unconfigured"; // unconfigured | checking | online | error
    public List<String> magpieModels = new ArrayList<>();
    public String magpieError = "";

    private static final Pattern TS_AUTH_URL = Pattern.compile("(https://[^\\s\"']+/(?:a|auth)/[^\\s\"']+)");
    private static final Pattern TS_IPV4 = Pattern.compile("\\b(100\\.(?:6[4-9]|[7-9]\\d|1[0-1]\\d|12[0-7])\\.\\d{1,3}\\.\\d{1,3})\\b");

    private boolean uiForeground = false;
    private String activeTab = "nodes";

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            boolean running = isCoreRunning();
            if (running) {
                fetchConnectionsAsync();
                if (settings.tailscale.enabled) {
                    refreshTailscaleStatusAsync();
                }
                if (uiForeground) {
                    if ("nodes".equals(activeTab)) fetchProxiesAsync();
                    else if ("console".equals(activeTab)) fetchLogsAsync();
                }
            } else if (KiteVpnService.isServiceRunning()) {
                onVpnStateChanged("running", null);
            }
            long delay = uiForeground ? ("console".equals(activeTab) ? 1500 : 2500) : 4500;
            mainHandler.postDelayed(this, delay);
        }
    };

    public KiteController(Context context, KiteStore store) {
        this.context = context.getApplicationContext();
        this.store = store;
        reloadFromDiskSync();
        if (KiteVpnService.isServiceRunning()) {
            coreState = "running";
        }
        mainHandler.postDelayed(pollTask, 1200);
    }

    public void addListener(Listener l) {
        listeners.addIfAbsent(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public void setUiState(boolean foreground, String tab) {
        this.uiForeground = foreground;
        this.activeTab = tab == null ? "nodes" : tab;
        if (foreground) {
            if (isCoreRunning()) {
                if ("nodes".equals(activeTab)) fetchProxiesAsync();
                else if ("console".equals(activeTab)) {
                    fetchLogsAsync();
                    fetchConnectionsAsync();
                }
                if (settings.tailscale.enabled) {
                    refreshTailscaleStatusAsync();
                    mainHandler.postDelayed(this::refreshTailscaleStatusAsync, 2000);
                }
            }
            if ("profiles".equals(activeTab)
                    && settings.magpie.endpoint != null
                    && !settings.magpie.endpoint.trim().isEmpty()
                    && "unconfigured".equals(magpieState)) {
                probeMagpieGateway();
            }
        }
    }

    public boolean isCoreRunning() {
        return "running".equals(coreState);
    }

    public Models.ProfileMeta getActiveProfile() {
        if (profiles.isEmpty()) return null;
        for (Models.ProfileMeta p : profiles) {
            if (p.id.equals(settings.activeProfileID)) return p;
        }
        return profiles.get(0);
    }

    public Models.ProxyItem getPrimaryGroup() {
        return groups.isEmpty() ? null : groups.get(0);
    }

    public Models.ProxyItem getCurrentGroup() {
        for (Models.ProxyItem g : groups) {
            if (g.name.equals(selectedGroup)) return g;
        }
        return getPrimaryGroup();
    }

    public String getStatusLine() {
        if (isCoreRunning()) {
            Models.ProxyItem primary = getPrimaryGroup();
            if (primary != null && primary.now != null && !primary.now.isEmpty()) {
                return NodeName.parse(primary.now).display;
            }
            return coreVersion.isEmpty() ? "Connected" : ("mihomo " + coreVersion);
        }
        if ("starting".equals(coreState)) return "Starting…";
        if ("failed".equals(coreState)) return "Core failed";
        return "Disconnected";
    }

    public static String defaultDeviceHostname() {
        String brand = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim().toLowerCase(Locale.US);
        String model = Build.MODEL == null ? "android" : Build.MODEL.trim().toLowerCase(Locale.US);
        String raw = model.startsWith(brand) ? model : (brand.isEmpty() ? model : (brand + "-" + model));
        String cleaned = raw.replaceAll("[^a-z0-9-]+", "-").replaceAll("^-+|-+$", "");
        if (cleaned.isEmpty()) cleaned = "kitelink-android";
        return cleaned.length() > 32 ? cleaned.substring(0, 32) : cleaned;
    }

    public String getEffectiveTailscaleHostname() {
        if (settings.tailscale.hostname != null && !settings.tailscale.hostname.trim().isEmpty()) {
            return settings.tailscale.hostname.trim();
        }
        return defaultDeviceHostname();
    }

    public void reloadFromDiskSync() {
        this.settings = store.loadSettings();
        this.profiles = store.loadProfiles();
        this.tailnetSnapshot = store.loadTailnetSnapshot();
        if (!settings.tailscale.enabled) {
            this.tailscaleState = "off";
            this.tailscaleAuthUrl = "";
            this.tailscaleSelfIp = "";
            this.tailscaleError = "";
        }
        if (settings.magpie.endpoint == null || settings.magpie.endpoint.trim().isEmpty()) {
            this.magpieState = "unconfigured";
            this.magpieModels = new ArrayList<>();
            this.magpieError = "";
        }
    }

    public void importExternalSyncAsync() {
        io.execute(() -> {
            boolean imported = store.ingestExternalSyncIfPresent();
            if (imported) {
                reloadFromDiskSync();
                notifyNotice("Synced desktop KiteLink configuration.", false);
                notifyChanged();
                if (KiteVpnService.isServiceRunning()) {
                    restartVpn();
                }
            }
        });
    }

    public void onVpnStateChanged(String state, String error) {
        mainHandler.post(() -> {
            coreState = state;
            coreError = error == null ? "" : error;
            if ("running".equals(state)) {
                autoTestedGroups.clear();
                fetchVersionAndProxiesAsync();
                fetchConnectionsAsync();
                if (settings.tailscale.enabled) {
                    kickTailscaleStartupAsync();
                }
            } else {
                proxies = new HashMap<>();
                groups = new ArrayList<>();
                downRate = 0;
                upRate = 0;
                lastConnSampleMs = 0;
                lastDownTotal = -1;
                lastUpTotal = -1;
                connections = new ArrayList<>();
                tailscaleState = settings.tailscale.enabled ? "off" : "off";
                tailscaleAuthUrl = "";
            }
            if ("failed".equals(state) && error != null && !error.isEmpty()) {
                notifyNotice(error, true);
            }
            notifyChanged();
        });
    }

    public void startVpn() {
        Intent i = new Intent(context, KiteVpnService.class);
        i.setAction(KiteVpnService.ACTION_START);
        context.startForegroundService(i);
    }

    public void stopVpn() {
        Intent i = new Intent(context, KiteVpnService.class);
        i.setAction(KiteVpnService.ACTION_STOP);
        context.startService(i);
    }

    public void restartVpn() {
        Intent i = new Intent(context, KiteVpnService.class);
        i.setAction(KiteVpnService.ACTION_RESTART);
        context.startForegroundService(i);
    }

    private ClashApi api() {
        return new ClashApi(settings.core.controllerPort, store.readSecret());
    }

    public void fetchVersionAndProxiesAsync() {
        io.execute(() -> {
            try {
                ClashApi a = api();
                String ver = a.version();
                Map<String, Models.ProxyItem> map = a.proxies();
                List<Models.ProxyItem> ordered = ClashApi.computeOrderedGroups(map);
                mainHandler.post(() -> {
                    coreVersion = ver;
                    applyProxies(map, ordered);
                });
            } catch (Exception ignored) {}
        });
    }

    public void fetchProxiesAsync() {
        if (!isCoreRunning()) return;
        io.execute(() -> {
            try {
                Map<String, Models.ProxyItem> map = api().proxies();
                List<Models.ProxyItem> ordered = ClashApi.computeOrderedGroups(map);
                mainHandler.post(() -> applyProxies(map, ordered));
            } catch (Exception ignored) {}
        });
    }

    private void applyProxies(Map<String, Models.ProxyItem> map, List<Models.ProxyItem> ordered) {
        this.proxies = map;
        this.groups = ordered;
        boolean found = false;
        for (Models.ProxyItem g : ordered) {
            if (g.name.equals(selectedGroup)) {
                found = true;
                break;
            }
        }
        if (!found) {
            selectedGroup = ordered.isEmpty() ? "" : ordered.get(0).name;
        }
        maybeAutoTestCurrentGroup();
        notifyChanged();
    }

    private void maybeAutoTestCurrentGroup() {
        if (!isCoreRunning() || !uiForeground) return;
        Models.ProxyItem g = getCurrentGroup();
        if (g == null || g.all == null || autoTestedGroups.contains(g.name) || testingNames.contains(g.name)) return;
        boolean hasTestable = false;
        boolean anyDelay = false;
        for (String name : g.all) {
            Models.ProxyItem p = proxies.get(name);
            if (p == null || NodeName.isBuiltin(p.type)) continue;
            hasTestable = true;
            if (ClashApi.resolveDelay(p, proxies) != null) {
                anyDelay = true;
                break;
            }
        }
        if (hasTestable && !anyDelay) {
            autoTestedGroups.add(g.name);
            testGroup(g.name);
        }
    }

    public void selectGroupTab(String groupName) {
        this.selectedGroup = groupName;
        maybeAutoTestCurrentGroup();
        notifyChanged();
    }

    public void selectNode(String groupName, String nodeName) {
        if (!isCoreRunning() || groupName == null || nodeName == null) return;
        // Optimistic update
        Models.ProxyItem grp = proxies.get(groupName);
        if (grp != null) grp.now = nodeName;
        notifyChanged();

        io.execute(() -> {
            try {
                api().select(groupName, nodeName);
                // Persist selection in active profile
                List<Models.ProfileMeta> list = store.loadProfiles();
                Models.ProfileMeta active = getActiveProfile();
                if (active != null) {
                    for (Models.ProfileMeta p : list) {
                        if (p.id.equals(active.id)) {
                            p.selections.put(groupName, nodeName);
                            break;
                        }
                    }
                    store.saveProfiles(list);
                }
                Map<String, Models.ProxyItem> map = api().proxies();
                List<Models.ProxyItem> ordered = ClashApi.computeOrderedGroups(map);
                mainHandler.post(() -> {
                    profiles = list;
                    applyProxies(map, ordered);
                    updateVpnNotif();
                    KiteTileService.requestTileSync(context);
                });
            } catch (Exception e) {
                notifyNotice("Failed to select node: " + e.getMessage(), true);
                fetchProxiesAsync();
            }
        });
    }

    public void unfixGroup(String groupName) {
        if (!isCoreRunning() || groupName == null) return;
        io.execute(() -> {
            try {
                api().unfix(groupName);
                List<Models.ProfileMeta> list = store.loadProfiles();
                Models.ProfileMeta active = getActiveProfile();
                if (active != null) {
                    for (Models.ProfileMeta p : list) {
                        if (p.id.equals(active.id)) {
                            p.selections.remove(groupName);
                            break;
                        }
                    }
                    store.saveProfiles(list);
                }
                mainHandler.post(() -> profiles = list);
                fetchProxiesAsync();
            } catch (Exception e) {
                notifyNotice("Failed to reset group: " + e.getMessage(), true);
            }
        });
    }

    public void setMode(String newMode) {
        if (newMode == null || newMode.equals(settings.core.mode)) return;
        settings.core.mode = newMode;
        store.saveSettings(settings);
        notifyChanged();
        if (isCoreRunning()) {
            io.execute(() -> {
                try {
                    api().patchMode(newMode);
                    mainHandler.post(this::updateVpnNotif);
                } catch (Exception e) {
                    notifyNotice("Failed to change mode: " + e.getMessage(), true);
                }
            });
        }
    }

    public void testGroup(String groupName) {
        if (!isCoreRunning() || groupName == null || testingNames.contains(groupName)) return;
        testingNames.add(groupName);
        notifyChanged();
        String url = settings.core.latencyURL;
        int timeout = settings.core.latencyTimeoutMs;
        io.execute(() -> {
            try {
                api().delayGroup(groupName, url, timeout);
            } catch (Exception ignored) {
            } finally {
                testingNames.remove(groupName);
                fetchProxiesAsync();
                notifyChanged();
            }
        });
    }

    public void testNode(String nodeName) {
        if (!isCoreRunning() || nodeName == null || testingNames.contains(nodeName)) return;
        testingNames.add(nodeName);
        notifyChanged();
        String url = settings.core.latencyURL;
        int timeout = settings.core.latencyTimeoutMs;
        io.execute(() -> {
            try {
                api().delayNode(nodeName, url, timeout);
            } catch (Exception ignored) {
            } finally {
                testingNames.remove(nodeName);
                fetchProxiesAsync();
                notifyChanged();
            }
        });
    }

    public void fetchConnectionsAsync() {
        if (!isCoreRunning()) return;
        io.execute(() -> {
            try {
                Models.ConnectionsSnapshot snap = api().connections();
                long now = System.currentTimeMillis();
                double dlRate = downRate;
                double ulRate = upRate;
                if (lastConnSampleMs > 0 && now > lastConnSampleMs
                        && snap.downloadTotal >= lastDownTotal && snap.uploadTotal >= lastUpTotal) {
                    double dt = (now - lastConnSampleMs) / 1000.0;
                    dlRate = (snap.downloadTotal - lastDownTotal) / dt;
                    ulRate = (snap.uploadTotal - lastUpTotal) / dt;
                }
                lastDownTotal = snap.downloadTotal;
                lastUpTotal = snap.uploadTotal;
                lastConnSampleMs = now;
                double finalDl = dlRate;
                double finalUl = ulRate;
                mainHandler.post(() -> {
                    downRate = finalDl;
                    upRate = finalUl;
                    downloadTotal = snap.downloadTotal;
                    uploadTotal = snap.uploadTotal;
                    connections = snap.connections;
                    updateVpnNotif();
                    notifyChanged();
                });
            } catch (Exception ignored) {}
        });
    }

    private void updateVpnNotif() {
        if (!isCoreRunning()) return;
        String modeCap = settings.core.mode.isEmpty() ? "Rule"
                : Character.toUpperCase(settings.core.mode.charAt(0)) + settings.core.mode.substring(1);
        String line = getStatusLine();
        if (downRate > 0 || upRate > 0) {
            line = line + "  ·  ↓ " + NodeName.formatRate(downRate) + "  ↑ " + NodeName.formatRate(upRate);
        }
        KiteVpnService.updateNotificationMeta("KiteLink · " + modeCap, line);
    }

    public void closeAllConnections() {
        if (!isCoreRunning()) return;
        io.execute(() -> {
            try {
                api().closeAllConnections();
                notifyNotice("Closed all connections.", false);
                fetchConnectionsAsync();
            } catch (Exception e) {
                notifyNotice("Error: " + e.getMessage(), true);
            }
        });
    }

    public void closeConnection(String id) {
        if (!isCoreRunning() || id == null) return;
        io.execute(() -> {
            try {
                api().closeConnection(id);
                fetchConnectionsAsync();
            } catch (Exception ignored) {}
        });
    }

    public void fetchLogsAsync() {
        io.execute(() -> {
            List<Models.LogEntry> entries = store.readRecentLogs(200);
            mainHandler.post(() -> {
                logLines = entries;
                notifyChanged();
            });
        });
    }

    public void clearLogs() {
        io.execute(() -> {
            store.clearLogs();
            mainHandler.post(() -> {
                logLines = new ArrayList<>();
                notifyChanged();
            });
        });
    }

    // -------------------------------------------------------- Profiles

    public void activateProfile(String id) {
        if (id == null || id.equals(settings.activeProfileID)) return;
        settings.activeProfileID = id;
        store.saveSettings(settings);
        selectedGroup = "";
        autoTestedGroups.clear();
        notifyChanged();
        if (isCoreRunning()) {
            notifyNotice("Switching profile…", false);
            restartVpn();
        } else {
            notifyNotice("Switched active profile.", false);
        }
    }

    private String effectiveUA(Models.ProfileMeta prof) {
        if (prof != null && !prof.userAgent.isEmpty()) return prof.userAgent;
        if (!settings.subscriptionUserAgent.isEmpty()) return settings.subscriptionUserAgent;
        return Models.DEFAULT_USER_AGENT;
    }

    public void addSubscription(String url, String name, ResultCallback cb) {
        setBusy(true);
        io.execute(() -> {
            try {
                SubscriptionFetcher.FetchResult r = SubscriptionFetcher.fetch(url, effectiveUA(null), null);
                String pid = KiteStore.newProfileId();
                store.writeProfileYaml(pid, r.text);
                String host = "Subscription";
                try {
                    String h = Uri.parse(url.trim()).getHost();
                    if (h != null && !h.isEmpty()) host = h;
                } catch (Exception ignored) {}

                Models.ProfileMeta p = new Models.ProfileMeta();
                p.id = pid;
                p.name = (name != null && !name.trim().isEmpty()) ? name.trim() : (!r.name.isEmpty() ? r.name : host);
                p.url = url.trim();
                p.autoUpdate = true;
                p.updateIntervalHours = r.updateIntervalHours > 0 ? r.updateIntervalHours : 24;
                p.updatedAt = NodeName.nowIso();
                p.usage = r.usage;
                p.homeURL = r.homeURL;

                List<Models.ProfileMeta> list = store.loadProfiles();
                list.add(p);
                store.saveProfiles(list);

                boolean shouldActivate = list.size() == 1 || settings.activeProfileID.isEmpty();
                if (shouldActivate) {
                    settings.activeProfileID = pid;
                    store.saveSettings(settings);
                }
                mainHandler.post(() -> {
                    profiles = list;
                    setBusy(false);
                    notifyNotice("Imported " + p.name + ".", false);
                    if (shouldActivate && isCoreRunning()) restartVpn();
                    if (cb != null) cb.onResult(true, p.name);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Import failed" : e.getMessage();
                mainHandler.post(() -> {
                    setBusy(false);
                    notifyNotice(msg, true);
                    if (cb != null) cb.onResult(false, msg);
                });
            }
        });
    }

    public void addProfileYamlContent(String name, String yamlText, ResultCallback cb) {
        setBusy(true);
        io.execute(() -> {
            try {
                SubscriptionFetcher.validateProfileText(yamlText);
                String pid = KiteStore.newProfileId();
                store.writeProfileYaml(pid, yamlText);
                Models.ProfileMeta p = new Models.ProfileMeta();
                p.id = pid;
                p.name = (name != null && !name.trim().isEmpty()) ? name.trim() : "Local Profile";
                p.autoUpdate = false;
                p.updatedAt = NodeName.nowIso();
                List<Models.ProfileMeta> list = store.loadProfiles();
                list.add(p);
                store.saveProfiles(list);
                boolean shouldActivate = list.size() == 1 || settings.activeProfileID.isEmpty();
                if (shouldActivate) {
                    settings.activeProfileID = pid;
                    store.saveSettings(settings);
                }
                mainHandler.post(() -> {
                    profiles = list;
                    setBusy(false);
                    notifyNotice("Imported " + p.name + ".", false);
                    if (shouldActivate && isCoreRunning()) restartVpn();
                    if (cb != null) cb.onResult(true, p.name);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Import failed" : e.getMessage();
                mainHandler.post(() -> {
                    setBusy(false);
                    notifyNotice(msg, true);
                    if (cb != null) cb.onResult(false, msg);
                });
            }
        });
    }

    public void updateProfile(String pid) {
        if (pid == null || updatingProfileIds.contains(pid)) return;
        updatingProfileIds.add(pid);
        notifyChanged();
        io.execute(() -> {
            List<Models.ProfileMeta> list = store.loadProfiles();
            Models.ProfileMeta target = null;
            for (Models.ProfileMeta p : list) {
                if (p.id.equals(pid)) { target = p; break; }
            }
            if (target == null || !target.isRemote()) {
                updatingProfileIds.remove(pid);
                notifyChanged();
                return;
            }
            try {
                Integer proxyPort = (target.updateThroughProxy && isCoreRunning()) ? settings.core.mixedPort : null;
                SubscriptionFetcher.FetchResult r = SubscriptionFetcher.fetch(target.url, effectiveUA(target), proxyPort);
                store.writeProfileYaml(pid, r.text);
                if (r.usage != null) target.usage = r.usage;
                if (!r.homeURL.isEmpty()) target.homeURL = r.homeURL;
                if (target.updateIntervalHours <= 0) target.updateIntervalHours = r.updateIntervalHours > 0 ? r.updateIntervalHours : 24;
                target.updatedAt = NodeName.nowIso();
                target.lastError = "";
                store.saveProfiles(list);
                String name = target.name;
                mainHandler.post(() -> {
                    profiles = list;
                    updatingProfileIds.remove(pid);
                    notifyNotice("Updated " + name + ".", false);
                    notifyChanged();
                    if (pid.equals(settings.activeProfileID) && isCoreRunning()) {
                        restartVpn();
                    }
                });
            } catch (Exception e) {
                target.lastError = e.getMessage() == null ? "Update failed" : e.getMessage();
                store.saveProfiles(list);
                final String errName = target.name;
                final String errMsg = target.lastError;
                mainHandler.post(() -> {
                    profiles = list;
                    updatingProfileIds.remove(pid);
                    notifyNotice(errName + ": " + errMsg, true);
                    notifyChanged();
                });
            }
        });
    }

    public void updateAllProfiles() {
        for (Models.ProfileMeta p : new ArrayList<>(profiles)) {
            if (p.isRemote()) updateProfile(p.id);
        }
    }

    public void saveEditedProfile(Models.ProfileMeta updated) {
        io.execute(() -> {
            List<Models.ProfileMeta> list = store.loadProfiles();
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id.equals(updated.id)) {
                    list.set(i, updated);
                    break;
                }
            }
            store.saveProfiles(list);
            mainHandler.post(() -> {
                profiles = list;
                notifyNotice("Profile saved.", false);
                notifyChanged();
            });
        });
    }

    public void deleteProfile(String pid) {
        io.execute(() -> {
            List<Models.ProfileMeta> list = store.loadProfiles();
            list.removeIf(p -> p.id.equals(pid));
            store.removeProfileFiles(pid);
            store.saveProfiles(list);
            boolean wasActive = pid.equals(settings.activeProfileID);
            if (wasActive) {
                settings.activeProfileID = list.isEmpty() ? "" : list.get(0).id;
                store.saveSettings(settings);
            }
            mainHandler.post(() -> {
                profiles = list;
                notifyNotice("Profile deleted.", false);
                notifyChanged();
                if (wasActive && isCoreRunning()) {
                    if (list.isEmpty()) stopVpn();
                    else restartVpn();
                }
            });
        });
    }

    // -------------------------------------------------------- Overrides & Settings

    public String readOverride(String target) {
        return store.readOverride(target);
    }

    public void saveOverride(String target, String yamlText, ResultCallback cb) {
        setBusy(true);
        io.execute(() -> {
            try {
                if (yamlText != null && !yamlText.trim().isEmpty()) {
                    ConfigBuilder.parseYamlMapping(yamlText, "override");
                }
                // Validate merged config against mihomo -t if we have a profile
                String checkPid = "global".equals(target) ? settings.activeProfileID : target;
                String profYaml = (checkPid != null && !checkPid.isEmpty()) ? store.readProfileYaml(checkPid) : null;
                if (profYaml != null) {
                    String gOv = "global".equals(target) ? yamlText : store.readOverride("global");
                    String pOv = "global".equals(target) ? store.readOverride(checkPid) : yamlText;
                    String trial = ConfigBuilder.buildRuntimeConfig(
                            profYaml, gOv, pOv, settings.core, settings.tailscale, tailnetSnapshot, "check", false);
                    File checkFile = new File(store.getCoreDir(), "config.check.yaml");
                    KiteStore.atomicWrite(checkFile, trial);
                    try {
                        String err = NativeCore.nativeCheckConfig(
                                store.getMihomoBinaryPath(),
                                store.getCoreDir().getAbsolutePath(),
                                checkFile.getAbsolutePath());
                        if (err != null && !err.trim().isEmpty()) {
                            throw new IOException(err.trim());
                        }
                    } finally {
                        checkFile.delete();
                    }
                }
                store.writeOverride(target, yamlText);
                mainHandler.post(() -> {
                    setBusy(false);
                    notifyNotice("Saved " + ("global".equals(target) ? "global" : "profile") + " override.", false);
                    if (isCoreRunning() && ("global".equals(target) || target.equals(settings.activeProfileID))) {
                        restartVpn();
                    }
                    if (cb != null) cb.onResult(true, "");
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Invalid YAML" : e.getMessage();
                mainHandler.post(() -> {
                    setBusy(false);
                    notifyNotice(msg, true);
                    if (cb != null) cb.onResult(false, msg);
                });
            }
        });
    }

    public void applySettings(Models.AppSettings updated, boolean restartCoreIfRunning) {
        this.settings = updated;
        store.saveSettings(updated);
        notifyChanged();
        if (restartCoreIfRunning && isCoreRunning()) {
            notifyNotice("Applying settings…", false);
            restartVpn();
        } else {
            notifyNotice("Settings saved.", false);
        }
    }

    public void updateGeoDatabases() {
        if (!isCoreRunning()) {
            notifyNotice("Start VPN first to update Geo databases.", true);
            return;
        }
        setBusy(true);
        io.execute(() -> {
            try {
                api().updateGeo();
                mainHandler.post(() -> {
                    setBusy(false);
                    notifyNotice("Geo databases updated.", false);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    setBusy(false);
                    notifyNotice("Geo update failed: " + e.getMessage(), true);
                });
            }
        });
    }

    // -------------------------------------------------------- Tailscale (mihomo tsnet)

    public void toggleTailscale(boolean enabled) {
        Models.AppSettings next = settings.copy();
        next.tailscale.enabled = enabled;
        if (enabled && (next.tailscale.hostname == null || next.tailscale.hostname.trim().isEmpty())) {
            next.tailscale.hostname = defaultDeviceHostname();
        }
        this.settings = next;
        store.saveSettings(next);
        if (!enabled) {
            tailscaleState = "off";
            tailscaleAuthUrl = "";
            tailscaleError = "";
        } else if (isCoreRunning()) {
            tailscaleState = "starting";
        }
        notifyChanged();
        if (isCoreRunning()) {
            notifyNotice(enabled ? "Enabling Tailnet inside tunnel…" : "Disabling Tailnet…", false);
            restartVpn();
        } else if (enabled) {
            notifyNotice("Tailnet enabled. Connect VPN to join your tailnet.", false);
        }
    }

    public void updateTailscaleSettings(Models.TailscaleSettings updated) {
        Models.AppSettings next = settings.copy();
        next.tailscale = updated.copy();
        if (next.tailscale.hostname == null || next.tailscale.hostname.trim().isEmpty()) {
            next.tailscale.hostname = defaultDeviceHostname();
        }
        this.settings = next;
        store.saveSettings(next);
        notifyChanged();
        if (isCoreRunning() && next.tailscale.enabled) {
            tailscaleState = "starting";
            notifyNotice("Applying Tailnet settings…", false);
            restartVpn();
        } else {
            notifyNotice("Tailnet settings saved.", false);
        }
    }

    public void resetTailscaleNode() {
        io.execute(() -> {
            store.resetTailscaleState();
            mainHandler.post(() -> {
                tailscaleAuthUrl = "";
                tailscaleSelfIp = "";
                tailscaleError = "";
                tailscaleState = settings.tailscale.enabled && isCoreRunning() ? "starting" : "off";
                notifyNotice("Cleared Tailscale node identity.", false);
                notifyChanged();
                if (isCoreRunning() && settings.tailscale.enabled) {
                    restartVpn();
                }
            });
        });
    }

    public void reconnectTailscale() {
        if (!settings.tailscale.enabled) return;
        if (!isCoreRunning()) {
            startVpn();
            return;
        }
        tailscaleAuthUrl = "";
        tailscaleError = "";
        tailscaleState = "starting";
        notifyNotice("Refreshing Tailnet session…", false);
        notifyChanged();
        restartVpn();
    }

    public void kickTailscaleStartupAsync() {
        if (!settings.tailscale.enabled || (!isCoreRunning() && !KiteVpnService.isServiceRunning())) return;
        mainHandler.post(() -> {
            if (!"connected".equals(tailscaleState)) {
                tailscaleState = "starting";
            }
            tailscaleError = "";
            notifyChanged();
        });
        io.execute(() -> {
            try {
                // Dialing the Tailscale outbound once wakes up mihomo's lazy tsnet.Server
                api().delayNode("Tailscale", "http://100.100.100.100", 4000);
            } catch (Exception ignored) {
                // Expected when awaiting OAuth or 100.100.100.100 returns non-204
            }
            refreshTailscaleStatusAsync();
        });
    }

    public void refreshTailscaleStatusAsync() {
        if (!settings.tailscale.enabled || !isCoreRunning()) return;
        io.execute(() -> {
            List<Models.LogEntry> logs = store.readRecentLogs(250);
            // Only examine logs from the current mihomo run (after the last startup marker)
            int startIdx = 0;
            for (int i = logs.size() - 1; i >= 0; i--) {
                String p = logs.get(i).payload == null ? "" : logs.get(i).payload;
                if (p.contains("Start initial configuration in progress")) {
                    startIdx = i;
                    break;
                }
            }

            String foundAuth = "";
            String foundIp = tailscaleSelfIp;
            String foundErr = "";
            boolean sawRunning = false;
            boolean sawNeedsLogin = false;

            for (int i = startIdx; i < logs.size(); i++) {
                Models.LogEntry e = logs.get(i);
                String p = e.payload == null ? "" : e.payload;
                if (!p.contains("[Tailscale]")) continue;
                Matcher um = TS_AUTH_URL.matcher(p);
                if (um.find()) {
                    foundAuth = um.group(1);
                    sawNeedsLogin = true;
                    sawRunning = false;
                }
                if (p.contains("NeedsLogin")) {
                    sawNeedsLogin = true;
                    sawRunning = false;
                }
                if (p.contains("AuthLoop: state is Running") || p.contains("netmap: got new") || p.contains("Listening on") || p.contains("Tailscale up")) {
                    sawRunning = true;
                    sawNeedsLogin = false;
                }
                Matcher ipm = TS_IPV4.matcher(p);
                if (ipm.find()) {
                    String ip = ipm.group(1);
                    if (!"100.100.100.100".equals(ip)) {
                        foundIp = ip;
                    }
                }
                if ("error".equalsIgnoreCase(e.type) || (p.contains("authkey") && p.contains("invalid"))) {
                    foundErr = p;
                }
            }

            // Authoritative check 1: persisted authenticated profile inside tailscaled.state
            boolean hasAuthProfile = store.hasTailscaleState();

            // Authoritative check 2: live MagicDNS query via mihomo's tailscale://Tailscale transport.
            // Note: mihomo logs tsnet's "Running" transition at debug level only, so at default
            // info log-level, live MagicDNS + tailscaled.state are the ground truth.
            boolean dnsConnected = false;
            try {
                ClashApi a = api();
                String suffix = tailnetSnapshot.magicDnsSuffix == null ? "" : tailnetSnapshot.magicDnsSuffix.trim();
                String selfHost = getEffectiveTailscaleHostname();
                if (!suffix.isEmpty() && !selfHost.isEmpty()) {
                    String selfRes = a.queryDnsA(selfHost + "." + suffix);
                    if (!selfRes.isEmpty() && TS_IPV4.matcher(selfRes).find() && !"100.100.100.100".equals(selfRes)) {
                        foundIp = selfRes;
                        dnsConnected = true;
                    }
                }
                if (!dnsConnected && tailnetSnapshot.peers != null) {
                    for (Models.TailscalePeer peer : tailnetSnapshot.peers) {
                        if (peer.dnsName != null && !peer.dnsName.isEmpty()) {
                            String peerRes = a.queryDnsA(peer.dnsName);
                            if (!peerRes.isEmpty() && TS_IPV4.matcher(peerRes).find()) {
                                dnsConnected = true;
                            }
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {}

            String nextState;
            if (dnsConnected || hasAuthProfile || sawRunning) {
                nextState = "connected";
                foundAuth = "";
                foundErr = "";
            } else if (sawNeedsLogin || !foundAuth.isEmpty()) {
                nextState = "needs_auth";
            } else if (!foundErr.isEmpty()) {
                nextState = "error";
            } else {
                nextState = "starting";
            }

            final String fState = nextState;
            final String fAuth = foundAuth;
            final String fIp = foundIp;
            final String fErr = foundErr;
            mainHandler.post(() -> {
                boolean changed = !fState.equals(tailscaleState)
                        || !fAuth.equals(tailscaleAuthUrl)
                        || !fIp.equals(tailscaleSelfIp)
                        || !fErr.equals(tailscaleError);
                tailscaleState = fState;
                tailscaleAuthUrl = fAuth;
                tailscaleSelfIp = fIp;
                tailscaleError = fErr;
                if (changed) notifyChanged();
            });
        });
    }

    public void pingTailnetPeer(String peerKey, String hostOrIp) {
        if (!isCoreRunning() || !settings.tailscale.enabled || pingingPeers.contains(peerKey)) return;
        pingingPeers.add(peerKey);
        notifyChanged();
        io.execute(() -> {
            int delayMs = -1;
            try {
                // Test reachability via mihomo's Tailscale outbound
                int d = api().delayNode("Tailscale", "http://" + hostOrIp, 4000);
                delayMs = d > 0 ? d : 0;
            } catch (Exception e) {
                delayMs = 0;
            } finally {
                peerLatencies.put(peerKey, delayMs);
                pingingPeers.remove(peerKey);
                notifyChanged();
            }
        });
    }

    // -------------------------------------------------------- AI Plans / Magpie Gateway

    public void saveMagpieSettings(Models.MagpieSettings updated) {
        Models.AppSettings next = settings.copy();
        next.magpie = updated.copy();
        this.settings = next;
        store.saveSettings(next);
        if (updated.endpoint == null || updated.endpoint.trim().isEmpty()) {
            magpieState = "unconfigured";
            magpieModels = new ArrayList<>();
            magpieError = "";
            notifyNotice("Magpie gateway cleared.", false);
            notifyChanged();
        } else {
            notifyNotice("Saved Magpie gateway.", false);
            probeMagpieGateway();
        }
    }

    public void probeMagpieGateway() {
        String raw = settings.magpie.endpoint == null ? "" : settings.magpie.endpoint.trim();
        if (raw.isEmpty()) {
            magpieState = "unconfigured";
            magpieModels = new ArrayList<>();
            magpieError = "";
            notifyChanged();
            return;
        }
        String base = raw.endsWith("/") ? raw.substring(0, raw.length() - 1) : raw;
        magpieState = "checking";
        magpieError = "";
        notifyChanged();

        io.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(base + "/v1/models");
                // Route through mihomo mixed-port if VPN is running so Tailnet endpoints (.ts.net) resolve!
                Proxy proxy = isCoreRunning()
                        ? new Proxy(Proxy.Type.HTTP, new InetSocketAddress("127.0.0.1", settings.core.mixedPort))
                        : Proxy.NO_PROXY;
                conn = (HttpURLConnection) url.openConnection(proxy);
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(6000);
                if (settings.magpie.apiKey != null && !settings.magpie.apiKey.trim().isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + settings.magpie.apiKey.trim());
                }
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new IOException("HTTP " + code);
                }
                String body;
                try (InputStream is = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
                    body = out.toString(StandardCharsets.UTF_8.name());
                }
                List<String> models = new ArrayList<>();
                JSONObject json = new JSONObject(body);
                JSONArray data = json.optJSONArray("data");
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject item = data.optJSONObject(i);
                        if (item != null) {
                            String id = item.optString("id", "");
                            if (!id.isEmpty()) models.add(id);
                        }
                    }
                }
                mainHandler.post(() -> {
                    magpieState = "online";
                    magpieModels = models;
                    magpieError = "";
                    notifyChanged();
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Unreachable" : e.getMessage();
                mainHandler.post(() -> {
                    magpieState = "error";
                    magpieError = msg;
                    notifyChanged();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    // -------------------------------------------------------- Helpers

    private void setBusy(boolean b) {
        mainHandler.post(() -> {
            busy = b;
            notifyChanged();
        });
    }

    private void notifyChanged() {
        mainHandler.post(() -> {
            for (Listener l : listeners) {
                try { l.onStateChanged(); } catch (Throwable ignored) {}
            }
        });
    }

    public void notifyNotice(String msg, boolean isError) {
        mainHandler.post(() -> {
            for (Listener l : listeners) {
                try { l.onNotice(msg, isError); } catch (Throwable ignored) {}
            }
        });
    }
}
