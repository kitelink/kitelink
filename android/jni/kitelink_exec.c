#include <jni.h>
#include <errno.h>
#include <fcntl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>

static void close_fds_above(int min_fd) {
    long max_fd = sysconf(_SC_OPEN_MAX);
    if (max_fd < 0 || max_fd > 4096) {
        max_fd = 4096;
    }
    for (int fd = min_fd; fd < (int)max_fd; fd++) {
        close(fd);
    }
}

JNIEXPORT jint JNICALL
Java_dev_kitelink_android_core_NativeCore_nativeSpawnMihomo(
    JNIEnv *env,
    jclass clazz,
    jstring jMihomoPath,
    jstring jHomeDir,
    jstring jConfigPath,
    jint tunFd,
    jstring jLogPath
) {
    (void)clazz;
    const char *mihomoPath = (*env)->GetStringUTFChars(env, jMihomoPath, NULL);
    const char *homeDir = (*env)->GetStringUTFChars(env, jHomeDir, NULL);
    const char *configPath = (*env)->GetStringUTFChars(env, jConfigPath, NULL);
    const char *logPath = (*env)->GetStringUTFChars(env, jLogPath, NULL);

    if (!mihomoPath || !homeDir || !configPath || !logPath) {
        if (mihomoPath) (*env)->ReleaseStringUTFChars(env, jMihomoPath, mihomoPath);
        if (homeDir) (*env)->ReleaseStringUTFChars(env, jHomeDir, homeDir);
        if (configPath) (*env)->ReleaseStringUTFChars(env, jConfigPath, configPath);
        if (logPath) (*env)->ReleaseStringUTFChars(env, jLogPath, logPath);
        return -1;
    }

    // Rotate log if larger than 2 MB
    struct stat st;
    if (stat(logPath, &st) == 0 && st.st_size > 2 * 1024 * 1024) {
        unlink(logPath);
    }

    int logFd = open(logPath, O_CREAT | O_WRONLY | O_APPEND, 0600);
    if (logFd < 0) {
        logFd = open("/dev/null", O_WRONLY);
    }

    pid_t pid = fork();
    if (pid == 0) {
        // Child process
        setsid();

        int devnull = open("/dev/null", O_RDONLY);
        if (devnull >= 0) {
            dup2(devnull, STDIN_FILENO);
            if (devnull > 2) close(devnull);
        }

        if (logFd >= 0) {
            dup2(logFd, STDOUT_FILENO);
            dup2(logFd, STDERR_FILENO);
        }

        int keep_up_to = 3;
        if (tunFd >= 0) {
            if (tunFd != 3) {
                if (dup2(tunFd, 3) < 0) {
                    _exit(125);
                }
            }
            int flags = fcntl(3, F_GETFD);
            if (flags >= 0) {
                fcntl(3, F_SETFD, flags & ~FD_CLOEXEC);
            }
            keep_up_to = 4;
        }

        close_fds_above(keep_up_to);

        setenv("HOME", homeDir, 1);
        setenv("SAFE_PATHS", homeDir, 1);

        execl(mihomoPath, "mihomo", "-d", homeDir, "-f", configPath, (char *)NULL);
        _exit(127);
    }

    if (logFd >= 0) {
        close(logFd);
    }

    (*env)->ReleaseStringUTFChars(env, jMihomoPath, mihomoPath);
    (*env)->ReleaseStringUTFChars(env, jHomeDir, homeDir);
    (*env)->ReleaseStringUTFChars(env, jConfigPath, configPath);
    (*env)->ReleaseStringUTFChars(env, jLogPath, logPath);

    return (jint)pid;
}

JNIEXPORT void JNICALL
Java_dev_kitelink_android_core_NativeCore_nativeStopProcess(
    JNIEnv *env,
    jclass clazz,
    jint pid
) {
    (void)env;
    (void)clazz;
    if (pid <= 1) return;

    kill(-pid, SIGTERM);
    kill(pid, SIGTERM);

    int status = 0;
    for (int i = 0; i < 15; i++) {
        pid_t r = waitpid(pid, &status, WNOHANG);
        if (r == pid || (r < 0 && errno == ECHILD)) {
            return;
        }
        usleep(100000); // 100ms
    }

    kill(-pid, SIGKILL);
    kill(pid, SIGKILL);
    waitpid(pid, &status, 0);
}

JNIEXPORT jboolean JNICALL
Java_dev_kitelink_android_core_NativeCore_nativeIsProcessAlive(
    JNIEnv *env,
    jclass clazz,
    jint pid
) {
    (void)env;
    (void)clazz;
    if (pid <= 1) return JNI_FALSE;

    int status = 0;
    pid_t r = waitpid(pid, &status, WNOHANG);
    if (r == 0) {
        return JNI_TRUE;
    }
    if (r == pid) {
        return JNI_FALSE;
    }
    return (kill(pid, 0) == 0) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_dev_kitelink_android_core_NativeCore_nativeCheckConfig(
    JNIEnv *env,
    jclass clazz,
    jstring jMihomoPath,
    jstring jHomeDir,
    jstring jConfigPath
) {
    (void)clazz;
    const char *mihomoPath = (*env)->GetStringUTFChars(env, jMihomoPath, NULL);
    const char *homeDir = (*env)->GetStringUTFChars(env, jHomeDir, NULL);
    const char *configPath = (*env)->GetStringUTFChars(env, jConfigPath, NULL);

    if (!mihomoPath || !homeDir || !configPath) {
        if (mihomoPath) (*env)->ReleaseStringUTFChars(env, jMihomoPath, mihomoPath);
        if (homeDir) (*env)->ReleaseStringUTFChars(env, jHomeDir, homeDir);
        if (configPath) (*env)->ReleaseStringUTFChars(env, jConfigPath, configPath);
        return (*env)->NewStringUTF(env, "Invalid arguments");
    }

    int pipefd[2];
    if (pipe(pipefd) != 0) {
        (*env)->ReleaseStringUTFChars(env, jMihomoPath, mihomoPath);
        (*env)->ReleaseStringUTFChars(env, jHomeDir, homeDir);
        (*env)->ReleaseStringUTFChars(env, jConfigPath, configPath);
        return (*env)->NewStringUTF(env, "pipe failed");
    }

    pid_t pid = fork();
    if (pid == 0) {
        close(pipefd[0]);
        int devnull = open("/dev/null", O_RDONLY);
        if (devnull >= 0) {
            dup2(devnull, STDIN_FILENO);
            if (devnull > 2) close(devnull);
        }
        dup2(pipefd[1], STDOUT_FILENO);
        dup2(pipefd[1], STDERR_FILENO);
        close(pipefd[1]);
        close_fds_above(3);

        setenv("HOME", homeDir, 1);
        setenv("SAFE_PATHS", homeDir, 1);

        execl(mihomoPath, "mihomo", "-t", "-d", homeDir, "-f", configPath, (char *)NULL);
        _exit(127);
    }

    close(pipefd[1]);

    char buf[8192];
    size_t total = 0;
    ssize_t n;
    while (total < sizeof(buf) - 1 && (n = read(pipefd[0], buf + total, sizeof(buf) - 1 - total)) > 0) {
        total += (size_t)n;
    }
    buf[total] = '\0';
    close(pipefd[0]);

    int status = 0;
    if (pid > 0) {
        waitpid(pid, &status, 0);
    }

    (*env)->ReleaseStringUTFChars(env, jMihomoPath, mihomoPath);
    (*env)->ReleaseStringUTFChars(env, jHomeDir, homeDir);
    (*env)->ReleaseStringUTFChars(env, jConfigPath, configPath);

    if (pid > 0 && WIFEXITED(status) && WEXITSTATUS(status) == 0) {
        return NULL;
    }

    return (*env)->NewStringUTF(env, total > 0 ? buf : "mihomo config check failed");
}
