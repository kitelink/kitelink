package dev.kitelink.android.core;

public final class NativeCore {
    static {
        System.loadLibrary("kitelink_exec");
    }

    public static native int nativeSpawnMihomo(
            String mihomoPath,
            String homeDir,
            String configPath,
            int tunFd,
            String logPath
    );

    public static native void nativeStopProcess(int pid);

    public static native boolean nativeIsProcessAlive(int pid);

    public static native String nativeCheckConfig(
            String mihomoPath,
            String homeDir,
            String configPath
    );
}
