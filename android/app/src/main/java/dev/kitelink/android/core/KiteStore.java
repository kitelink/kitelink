package dev.kitelink.android.core;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import dev.kitelink.android.model.Models;

/**
 * Persists KiteLink data in the exact same JSON/YAML schema as desktop KiteLink.
 */
public final class KiteStore {
    private static final String TAG = "KiteStore";
    private static final String ID_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RNG = new SecureRandom();
    private static final Pattern LOG_PATTERN = Pattern.compile("level=(\\w+)\\s+msg=(.*)$");

    private final Context context;
    private final File rootDir;
    private final File profilesDir;
    private final File overridesDir;
    private final File coreDir;
    private final File logsDir;

    public KiteStore(Context context) {
        this.context = context.getApplicationContext();
        this.rootDir = new File(this.context.getFilesDir(), "kitelink");
        this.profilesDir = new File(rootDir, "profiles");
        this.overridesDir = new File(rootDir, "overrides");
        this.coreDir = new File(rootDir, "core");
        this.logsDir = new File(rootDir, "logs");
        ensureDirs();
    }

    public void ensureDirs() {
        rootDir.mkdirs();
        profilesDir.mkdirs();
        overridesDir.mkdirs();
        coreDir.mkdirs();
        logsDir.mkdirs();
    }

    public File getRootDir() { return rootDir; }
    public File getCoreDir() { return coreDir; }
    public File getSettingsFile() { return new File(rootDir, "settings.json"); }
    public File getProfilesFile() { return new File(rootDir, "profiles.json"); }
    public File getTailnetPeersFile() { return new File(rootDir, "tailscale-peers.json"); }
    public File getTailscaleStateDir() { return new File(coreDir, "tailscale"); }
    public File getRuntimeConfigFile() { return new File(coreDir, "config.yaml"); }
    public File getSecretFile() { return new File(coreDir, "secret"); }
    public File getCoreLogFile() { return new File(logsDir, "core.log"); }

    public File getProfileFile(String id) {
        return new File(profilesDir, id + ".yaml");
    }

    public File getOverrideFile(String target) {
        String name = (target == null || target.isEmpty() || "global".equals(target)) ? "global" : target;
        return new File(overridesDir, name + ".yaml");
    }

    public String getMihomoBinaryPath() {
        return new File(context.getApplicationInfo().nativeLibraryDir, "libmihomo.so").getAbsolutePath();
    }

    public static String newProfileId() {
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            sb.append(ID_ALPHABET.charAt(RNG.nextInt(ID_ALPHABET.length())));
        }
        return sb.toString();
    }

    public synchronized Models.AppSettings loadSettings() {
        File f = getSettingsFile();
        if (!f.exists()) return new Models.AppSettings();
        try {
            String raw = readText(f);
            return Models.AppSettings.fromJson(new JSONObject(raw));
        } catch (Exception e) {
            Log.w(TAG, "Failed to read settings.json", e);
            return new Models.AppSettings();
        }
    }

    public synchronized void saveSettings(Models.AppSettings s) {
        try {
            atomicWrite(getSettingsFile(), s.toJson().toString(2) + "\n");
        } catch (Exception e) {
            Log.e(TAG, "Failed to save settings.json", e);
        }
    }

    public synchronized List<Models.ProfileMeta> loadProfiles() {
        List<Models.ProfileMeta> out = new ArrayList<>();
        File f = getProfilesFile();
        if (!f.exists()) return out;
        try {
            JSONArray arr = new JSONArray(readText(f));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Models.ProfileMeta.fromJson(o));
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to read profiles.json", e);
        }
        return out;
    }

    public synchronized void saveProfiles(List<Models.ProfileMeta> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Models.ProfileMeta p : list) {
                arr.put(p.toJson());
            }
            atomicWrite(getProfilesFile(), arr.toString(2) + "\n");
        } catch (Exception e) {
            Log.e(TAG, "Failed to save profiles.json", e);
        }
    }

    public synchronized String readProfileYaml(String id) {
        File f = getProfileFile(id);
        if (!f.exists()) return null;
        try {
            return readText(f);
        } catch (IOException e) {
            return null;
        }
    }

    public synchronized void writeProfileYaml(String id, String yaml) throws IOException {
        atomicWrite(getProfileFile(id), yaml);
    }

    public synchronized void removeProfileFiles(String id) {
        getProfileFile(id).delete();
        getOverrideFile(id).delete();
    }

    public synchronized String readOverride(String target) {
        File f = getOverrideFile(target);
        if (!f.exists()) return "";
        try {
            return readText(f);
        } catch (IOException e) {
            return "";
        }
    }

    public synchronized void writeOverride(String target, String yaml) throws IOException {
        File f = getOverrideFile(target);
        if (yaml == null || yaml.trim().isEmpty()) {
            f.delete();
        } else {
            atomicWrite(f, yaml);
        }
    }

    public synchronized String getOrCreateSecret() {
        File f = getSecretFile();
        if (f.exists()) {
            try {
                String s = readText(f).trim();
                if (!s.isEmpty()) return s;
            } catch (IOException ignored) {}
        }
        byte[] b = new byte[16];
        RNG.nextBytes(b);
        StringBuilder sb = new StringBuilder(32);
        for (byte v : b) sb.append(String.format("%02x", v));
        String s = sb.toString();
        try {
            atomicWrite(f, s + "\n");
        } catch (IOException ignored) {}
        return s;
    }

    public synchronized String readSecret() {
        File f = getSecretFile();
        if (!f.exists()) return "";
        try {
            return readText(f).trim();
        } catch (IOException e) {
            return "";
        }
    }

    public synchronized List<Models.LogEntry> readRecentLogs(int limit) {
        List<Models.LogEntry> out = new ArrayList<>();
        File f = getCoreLogFile();
        if (!f.exists()) return out;
        try {
            String raw = readText(f);
            String[] lines = raw.split("\\r?\\n");
            int start = Math.max(0, lines.length - limit);
            for (int i = start; i < lines.length; i++) {
                String ln = lines[i].trim();
                if (ln.isEmpty()) continue;
                Matcher m = LOG_PATTERN.matcher(ln);
                if (m.find()) {
                    String lvl = m.group(1).toLowerCase();
                    String msg = m.group(2).trim();
                    if (msg.startsWith("\"") && msg.endsWith("\"") && msg.length() >= 2) {
                        msg = msg.substring(1, msg.length() - 1);
                    }
                    if (!msg.isEmpty()) out.add(new Models.LogEntry(lvl, msg));
                } else {
                    out.add(new Models.LogEntry("info", ln));
                }
            }
        } catch (IOException ignored) {}
        return out;
    }

    public synchronized Models.TailnetSnapshot loadTailnetSnapshot() {
        File f = getTailnetPeersFile();
        if (!f.exists()) return new Models.TailnetSnapshot();
        try {
            return Models.TailnetSnapshot.fromJson(new JSONObject(readText(f)));
        } catch (Exception e) {
            Log.w(TAG, "Failed to read tailscale-peers.json", e);
            return new Models.TailnetSnapshot();
        }
    }

    public synchronized boolean hasTailscaleState() {
        File stateFile = new File(getTailscaleStateDir(), "tailscaled.state");
        if (!stateFile.isFile() || stateFile.length() < 16) return false;
        try {
            JSONObject obj = new JSONObject(readText(stateFile));
            // Unauthenticated tsnet writes only "_machinekey". Once authenticated,
            // LocalBackend persists "_profiles" / "_current-profile" / "profile-*".
            JSONArray keys = obj.names();
            if (keys == null) return false;
            for (int i = 0; i < keys.length(); i++) {
                String k = keys.optString(i, "");
                if ("_current-profile".equals(k) || "_profiles".equals(k) || k.startsWith("profile-")) {
                    String v = obj.optString(k, "");
                    if (!v.isEmpty() && !"null".equals(v)) {
                        return true;
                    }
                }
            }
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    public synchronized void resetTailscaleState() {
        deleteRecursive(getTailscaleStateDir());
    }

    public synchronized void clearLogs() {
        try {
            atomicWrite(getCoreLogFile(), "");
        } catch (IOException ignored) {}
    }

    /**
     * Imports a synced desktop KiteLink bundle from external files dir ("sync.zip")
     * into private app storage and wipes the staging zip afterwards.
     */
    public synchronized boolean ingestExternalSyncIfPresent() {
        File extRoot = context.getExternalFilesDir(null);
        if (extRoot == null) return false;
        File zipFile = new File(extRoot, "sync.zip");
        if (!zipFile.isFile()) return false;

        boolean imported = false;
        int profYamls = 0;
        int overrides = 0;
        int geoFiles = 0;
        boolean hasSettings = false;
        boolean hasProfilesJson = false;

        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.contains("..")) continue;
                String base = name.contains("/") ? name.substring(name.lastIndexOf('/') + 1) : name;
                if (base.startsWith("._")) continue;

                byte[] data = readAllBytes(zis);
                if ("profiles.json".equals(name)) {
                    writeBytesAtomic(getProfilesFile(), data);
                    hasProfilesJson = true;
                    imported = true;
                } else if ("tailscale-peers.json".equals(name)) {
                    writeBytesAtomic(getTailnetPeersFile(), data);
                    imported = true;
                } else if ("settings.json".equals(name)) {
                    Models.AppSettings existing = loadSettings();
                    Models.AppSettings incoming = Models.AppSettings.fromJson(
                            new JSONObject(new String(data, StandardCharsets.UTF_8)));
                    if (incoming.bypassApps.isEmpty() && !existing.bypassApps.isEmpty()) {
                        incoming.bypassApps = new ArrayList<>(existing.bypassApps);
                    }
                    if (!incoming.tailscale.enabled && existing.tailscale.enabled) {
                        incoming.tailscale = existing.tailscale.copy();
                    }
                    if (incoming.magpie.endpoint.isEmpty() && !existing.magpie.endpoint.isEmpty()) {
                        incoming.magpie = existing.magpie.copy();
                    }
                    saveSettings(incoming);
                    hasSettings = true;
                    imported = true;
                } else if (name.startsWith("profiles/") && base.endsWith(".yaml")) {
                    writeBytesAtomic(new File(profilesDir, base), data);
                    profYamls++;
                    imported = true;
                } else if (name.startsWith("overrides/") && base.endsWith(".yaml")) {
                    writeBytesAtomic(new File(overridesDir, base), data);
                    overrides++;
                    imported = true;
                } else if (name.startsWith("core/")
                        && (base.endsWith(".mmdb") || base.endsWith(".metadb") || base.endsWith(".dat"))) {
                    writeBytesAtomic(new File(coreDir, base), data);
                    geoFiles++;
                    imported = true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error importing sync.zip", e);
        } finally {
            zipFile.delete();
        }
        if (imported) {
            Log.i(TAG, "Imported sync.zip: settings=" + hasSettings
                    + " profilesJson=" + hasProfilesJson
                    + " profileYamls=" + profYamls
                    + " overrides=" + overrides
                    + " geoFiles=" + geoFiles);
        }
        return imported;
    }

    private static byte[] readAllBytes(ZipInputStream zis) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[32768];
        int n;
        while ((n = zis.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void writeBytesAtomic(File target, byte[] data) throws IOException {
        File parent = target.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, ".tmp-" + target.getName() + "-" + System.nanoTime());
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(data);
            fos.getFD().sync();
        }
        if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete();
            if (!tmp.renameTo(target)) {
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    fos.write(data);
                }
                tmp.delete();
            }
        }
    }

    public static void atomicWrite(File target, String content) throws IOException {
        File parent = target.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, ".tmp-" + target.getName() + "-" + System.nanoTime());
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            fos.getFD().sync();
        }
        if (!tmp.renameTo(target)) {
            // Fallback copy if rename fails across mounts
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
            tmp.delete();
        }
    }

    private static void copyFileAtomic(File src, File dst) throws IOException {
        File parent = dst.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, ".tmp-" + dst.getName() + "-" + System.nanoTime());
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.getFD().sync();
        }
        if (!tmp.renameTo(dst)) {
            if (dst.exists()) dst.delete();
            if (!tmp.renameTo(dst)) {
                tmp.delete();
                throw new IOException("Failed to move " + tmp + " to " + dst);
            }
        }
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) deleteRecursive(k);
            }
        }
        f.delete();
    }

    public static String readText(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }
}
