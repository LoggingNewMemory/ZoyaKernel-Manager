/*
 * ZoyaKernel Manager
 * Copyright (C) 2026 Kana Wesley Yamada
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#define _GNU_SOURCE
#include <jni.h>
#include <fcntl.h>
#include <unistd.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/syscall.h>
#include <sys/wait.h>
#include <sched.h>
#include <poll.h>
#include <time.h>
#include <stdlib.h>
#include <string.h>
#include <android/log.h>
#include <errno.h>
#include <dirent.h>
#include <signal.h>
#include <pthread.h>

#define LOG_TAG "ZoyaKernelIoctl"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

#define CMD_ZOYA_ELEVATE_ROOT 0x53554901
#define ZOYA_ELEVATE_MAGIC 0x4B414E4153550000ULL

// No-op: do not kill processes during startup to prevent restart loop collisions
static void kill_stale_manager_instances(void) {
}

// Probe whether the kernel supports KanaSU without altering thread credentials
static int probe_kernel_has_zoya(void) {
    int fd = open("/dev/null", O_RDWR);
    if (fd < 0) return 0;
    errno = 0;
    int ret = ioctl(fd, CMD_ZOYA_ELEVATE_ROOT, 0ULL);
    int err = errno;
    close(fd);
    return (ret == -EINVAL || err == EINVAL || ret == -EFAULT || err == EFAULT) ? 1 : 0;
}

// Tries to elevate the calling thread to true root via KanaSU kernel ioctl
static int elevate_thread_if_needed(void) {
    if (getuid() == 0) return 0;
    // Protect the UI thread from having its UID changed.
    // Changing the UI thread's UID breaks Android's InputMethodManager (keyboard),
    // WindowManager, and ViewRootImpl due to UID mismatch with system_server.
    if (gettid() == getpid()) return -1;

    int fd = open("/dev/null", O_RDWR);
    if (fd < 0) return -1;
    int ret = ioctl(fd, CMD_ZOYA_ELEVATE_ROOT, ZOYA_ELEVATE_MAGIC);
    close(fd);
    return ret;
}

JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeElevateThread(JNIEnv *env, jobject thiz) {
    int ret = elevate_thread_if_needed();
    return (ret == 0) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeKillStaleInstances(JNIEnv *env, jobject thiz) {
    elevate_thread_if_needed();
    kill_stale_manager_instances();
}

JNIEXPORT jint JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_sendIoctl(JNIEnv *env, jobject thiz, jlong cmd, jlong arg) {
    int fd = open("/dev/null", O_RDWR);
    if (fd < 0) {
        LOGE("Failed to open /dev/null: %d", errno);
        return -1;
    }

    int ret = ioctl(fd, (unsigned int)cmd, (unsigned long)arg);
    if (ret < 0) {
        LOGE("ioctl failed: %d", errno);
    } else {
        LOGI("ioctl %lx with arg %lx succeeded", (unsigned long)cmd, (unsigned long)arg);
    }

    close(fd);
    return ret;
}

JNIEXPORT jint JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeSendIoctl(JNIEnv *env, jobject thiz, jlong cmd, jlong arg) {
    return Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_sendIoctl(env, thiz, cmd, arg);
}

// Tests whether the kernel supports native root elevation without using fork
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_hasNativeRoot(JNIEnv *env, jobject thiz) {
    if (getuid() == 0) return JNI_TRUE;
    if (probe_kernel_has_zoya()) return JNI_TRUE;
    int ret = elevate_thread_if_needed();
    return (ret == 0) ? JNI_TRUE : JNI_FALSE;
}

struct proc_read_ctx {
    const char *path;
    char buf[512];
    ssize_t n;
};

static void *proc_read_worker(void *arg) {
    struct proc_read_ctx *ctx = (struct proc_read_ctx *)arg;
    elevate_thread_if_needed();
    int fd = open(ctx->path, O_RDONLY);
    if (fd >= 0) {
        ctx->n = read(fd, ctx->buf, sizeof(ctx->buf) - 1);
        close(fd);
    }
    return NULL;
}

static ssize_t read_proc_file(const char *path, char *out_buf, size_t max_len) {
    int fd = open(path, O_RDONLY);
    if (fd >= 0) {
        ssize_t n = read(fd, out_buf, max_len - 1);
        close(fd);
        if (n > 0) return n;
    }

    if (gettid() != getpid()) {
        elevate_thread_if_needed();
        fd = open(path, O_RDONLY);
        if (fd >= 0) {
            ssize_t n = read(fd, out_buf, max_len - 1);
            close(fd);
            if (n > 0) return n;
        }
    } else {
        // If called from the UI thread, spawn a quick worker pthread to elevate safely
        struct proc_read_ctx ctx;
        memset(&ctx, 0, sizeof(ctx));
        ctx.path = path;
        ctx.n = -1;
        pthread_t t;
        if (pthread_create(&t, NULL, proc_read_worker, &ctx) == 0) {
            pthread_join(t, NULL);
            if (ctx.n > 0) {
                size_t copy_len = ((size_t)ctx.n < max_len - 1) ? (size_t)ctx.n : max_len - 1;
                memcpy(out_buf, ctx.buf, copy_len);
                out_buf[copy_len] = '\0';
                return (ssize_t)copy_len;
            }
        }
    }
    return -1;
}

// Direct reading of /proc/version
JNIEXPORT jstring JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeReadProcVersion(JNIEnv *env, jobject thiz) {
    char buf[512] = {0};
    ssize_t n = read_proc_file("/proc/version", buf, sizeof(buf));
    if (n > 0) {
        buf[n] = '\0';
        return (*env)->NewStringUTF(env, buf);
    }
    return NULL;
}

// Direct reading of /proc/zoyakernel_manager_version
JNIEXPORT jstring JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeReadManagerVersion(JNIEnv *env, jobject thiz) {
    char buf[64] = {0};
    ssize_t n = read_proc_file("/proc/zoyakernel_manager_version", buf, sizeof(buf));
    if (n > 0) {
        buf[n] = '\0';
        return (*env)->NewStringUTF(env, buf);
    }
    return NULL;
}

// Writes a single configuration file directly to /data/ZoyaKernel/<feature>
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeWriteFeature(
    JNIEnv *env, jobject thiz, jstring name_jstr, jstring val_jstr) {
    if (!name_jstr || !val_jstr) return JNI_FALSE;
    const char *name = (*env)->GetStringUTFChars(env, name_jstr, NULL);
    const char *val = (*env)->GetStringUTFChars(env, val_jstr, NULL);
    if (!name || !val) {
        if (name) (*env)->ReleaseStringUTFChars(env, name_jstr, name);
        if (val) (*env)->ReleaseStringUTFChars(env, val_jstr, val);
        return JNI_FALSE;
    }

    elevate_thread_if_needed();
    mkdir("/data/ZoyaKernel", 0755);
    chmod("/data/ZoyaKernel", 0755);

    char filepath[256];
    snprintf(filepath, sizeof(filepath), "/data/ZoyaKernel/%s", name);
    int fd = open(filepath, O_WRONLY | O_CREAT | O_TRUNC, 0644);
    jboolean success = JNI_FALSE;
    if (fd >= 0) {
        write(fd, val, strlen(val));
        close(fd);
        chmod(filepath, 0644);
        success = JNI_TRUE;
    }

    (*env)->ReleaseStringUTFChars(env, name_jstr, name);
    (*env)->ReleaseStringUTFChars(env, val_jstr, val);
    return success;
}

// Writes all storage files directly to /data/ZoyaKernel/
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeWriteStorage(
    JNIEnv *env, jobject thiz,
    jstring zoya_thermal, jstring touch_boost, jstring qos_audio_tweaks, jstring off_screen_powersave,
    jstring cpuset_tweaks, jstring init_boot_performance, jstring zram_tweaks, jstring swappiness_tuner, jstring swappiness,
    jstring gov_enforcer, jstring governor) {

    const char *c_zoya_thermal = zoya_thermal ? (*env)->GetStringUTFChars(env, zoya_thermal, NULL) : "1";
    const char *c_touch = touch_boost ? (*env)->GetStringUTFChars(env, touch_boost, NULL) : "1";
    const char *c_qos_audio_tweaks = qos_audio_tweaks ? (*env)->GetStringUTFChars(env, qos_audio_tweaks, NULL) : "1";
    const char *c_off_screen_powersave = off_screen_powersave ? (*env)->GetStringUTFChars(env, off_screen_powersave, NULL) : "1";
    const char *c_cpuset_tweaks = cpuset_tweaks ? (*env)->GetStringUTFChars(env, cpuset_tweaks, NULL) : "1";
    const char *c_init_boot_performance = init_boot_performance ? (*env)->GetStringUTFChars(env, init_boot_performance, NULL) : "1";
    const char *c_zram_tweaks = zram_tweaks ? (*env)->GetStringUTFChars(env, zram_tweaks, NULL) : "1";
    const char *c_swappiness_tuner = swappiness_tuner ? (*env)->GetStringUTFChars(env, swappiness_tuner, NULL) : "1";
    const char *c_swappiness = swappiness ? (*env)->GetStringUTFChars(env, swappiness, NULL) : "30";
    const char *c_gov_enforcer = gov_enforcer ? (*env)->GetStringUTFChars(env, gov_enforcer, NULL) : "1";
    const char *c_governor = governor ? (*env)->GetStringUTFChars(env, governor, NULL) : "schedutil";

    elevate_thread_if_needed();
    mkdir("/data/ZoyaKernel", 0755);
    chmod("/data/ZoyaKernel", 0755);

    const char *files[] = {"zoya_thermal", "touch_boost", "qos_audio_tweaks", "off_screen_powersave", "cpuset_tweaks", "init_boot_performance", "zram_tweaks", "swappiness_tuner", "swappiness", "gov_enforcer", "governor"};
    const char *vals[]  = {c_zoya_thermal, c_touch, c_qos_audio_tweaks, c_off_screen_powersave, c_cpuset_tweaks, c_init_boot_performance, c_zram_tweaks, c_swappiness_tuner, c_swappiness, c_gov_enforcer, c_governor};

    int direct_ok = 1;
    for (int i = 0; i < 11; i++) {
        char path[256];
        snprintf(path, sizeof(path), "/data/ZoyaKernel/%s", files[i]);
        int fd = open(path, O_WRONLY | O_CREAT | O_TRUNC, 0644);
        if (fd >= 0) {
            write(fd, vals[i], strlen(vals[i]));
            close(fd);
            chmod(path, 0644);
        } else {
            direct_ok = 0;
            break;
        }
    }

    if (zoya_thermal) (*env)->ReleaseStringUTFChars(env, zoya_thermal, c_zoya_thermal);
    if (touch_boost) (*env)->ReleaseStringUTFChars(env, touch_boost, c_touch);
    if (qos_audio_tweaks) (*env)->ReleaseStringUTFChars(env, qos_audio_tweaks, c_qos_audio_tweaks);
    if (off_screen_powersave) (*env)->ReleaseStringUTFChars(env, off_screen_powersave, c_off_screen_powersave);
    if (cpuset_tweaks) (*env)->ReleaseStringUTFChars(env, cpuset_tweaks, c_cpuset_tweaks);
    if (init_boot_performance) (*env)->ReleaseStringUTFChars(env, init_boot_performance, c_init_boot_performance);
    if (zram_tweaks) (*env)->ReleaseStringUTFChars(env, zram_tweaks, c_zram_tweaks);
    if (swappiness_tuner) (*env)->ReleaseStringUTFChars(env, swappiness_tuner, c_swappiness_tuner);
    if (swappiness) (*env)->ReleaseStringUTFChars(env, swappiness, c_swappiness);
    if (gov_enforcer) (*env)->ReleaseStringUTFChars(env, gov_enforcer, c_gov_enforcer);
    if (governor) (*env)->ReleaseStringUTFChars(env, governor, c_governor);

    return direct_ok ? JNI_TRUE : JNI_FALSE;
}

// Reads configuration files directly from /data/ZoyaKernel/
JNIEXPORT jstring JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeReadStorage(JNIEnv *env, jobject thiz) {
    elevate_thread_if_needed();
    const char *files[] = {"zoya_thermal", "touch_boost", "qos_audio_tweaks", "off_screen_powersave", "cpuset_tweaks", "init_boot_performance", "zram_tweaks", "swappiness_tuner", "swappiness", "gov_enforcer", "governor"};
    char buf[2048] = {0};
    int found_any = 0;

    for (int i = 0; i < 11; i++) {
        char path[256];
        snprintf(path, sizeof(path), "/data/ZoyaKernel/%s", files[i]);
        int fd = open(path, O_RDONLY);
        if (fd >= 0) {
            char val[64] = {0};
            ssize_t n = read(fd, val, sizeof(val) - 1);
            close(fd);
            if (n > 0) {
                val[n] = '\0';
                char line[128];
                snprintf(line, sizeof(line), "%s=%s\n", files[i], val);
                strlcat(buf, line, sizeof(buf));
                found_any = 1;
            }
        }
    }

    if (found_any) {
        return (*env)->NewStringUTF(env, buf);
    }
    return NULL;
}

// Deletes /data/ZoyaKernel and all files inside it
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeResetStorage(JNIEnv *env, jobject thiz) {
    elevate_thread_if_needed();

    DIR *dir = opendir("/data/ZoyaKernel");
    if (dir) {
        struct dirent *entry;
        while ((entry = readdir(dir)) != NULL) {
            if (strcmp(entry->d_name, ".") == 0 || strcmp(entry->d_name, "..") == 0) {
                continue;
            }
            char path[256];
            snprintf(path, sizeof(path), "/data/ZoyaKernel/%s", entry->d_name);
            unlink(path);
        }
        closedir(dir);
    } else if (errno == ENOENT) {
        return JNI_TRUE;
    }

    if (rmdir("/data/ZoyaKernel") == 0 || errno == ENOENT) {
        return JNI_TRUE;
    }
    return JNI_FALSE;
}

// Executes a root shell command in a forked child inside PID 1's global mount namespace.
// Returns String[3]: { exitCode, stdout, stderr }.
JNIEXPORT jobjectArray JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeExecShell(
    JNIEnv *env, jobject thiz, jstring shell_jstr, jstring cmd_jstr, jint timeout_sec) {
    jclass strClass = (*env)->FindClass(env, "java/lang/String");
    jobjectArray result = (*env)->NewObjectArray(env, 3, strClass, NULL);
    if (!result) return NULL;

    if (!shell_jstr || !cmd_jstr) {
        (*env)->SetObjectArrayElement(env, result, 0, (*env)->NewStringUTF(env, "-1"));
        (*env)->SetObjectArrayElement(env, result, 1, (*env)->NewStringUTF(env, ""));
        (*env)->SetObjectArrayElement(env, result, 2, (*env)->NewStringUTF(env, "Invalid arguments"));
        return result;
    }

    const char *shell_arg = (*env)->GetStringUTFChars(env, shell_jstr, NULL);
    const char *cmd_arg = (*env)->GetStringUTFChars(env, cmd_jstr, NULL);
    if (!shell_arg || !cmd_arg) {
        if (shell_arg) (*env)->ReleaseStringUTFChars(env, shell_jstr, shell_arg);
        if (cmd_arg) (*env)->ReleaseStringUTFChars(env, cmd_jstr, cmd_arg);
        (*env)->SetObjectArrayElement(env, result, 0, (*env)->NewStringUTF(env, "-1"));
        (*env)->SetObjectArrayElement(env, result, 1, (*env)->NewStringUTF(env, ""));
        (*env)->SetObjectArrayElement(env, result, 2, (*env)->NewStringUTF(env, "Out of memory"));
        return result;
    }

    const char *shell_path = (strcmp(shell_arg, "sh") == 0) ? "/system/bin/sh" : shell_arg;
    char *shell_dup = strdup(shell_path);
    char *cmd_dup = strdup(cmd_arg);
    (*env)->ReleaseStringUTFChars(env, shell_jstr, shell_arg);
    (*env)->ReleaseStringUTFChars(env, cmd_jstr, cmd_arg);

    int out_pipe[2] = {-1, -1};
    int err_pipe[2] = {-1, -1};
    if (!shell_dup || !cmd_dup || pipe2(out_pipe, O_CLOEXEC) != 0 || pipe2(err_pipe, O_CLOEXEC) != 0) {
        free(shell_dup);
        free(cmd_dup);
        if (out_pipe[0] >= 0) close(out_pipe[0]);
        if (out_pipe[1] >= 0) close(out_pipe[1]);
        if (err_pipe[0] >= 0) close(err_pipe[0]);
        if (err_pipe[1] >= 0) close(err_pipe[1]);
        (*env)->SetObjectArrayElement(env, result, 0, (*env)->NewStringUTF(env, "-1"));
        (*env)->SetObjectArrayElement(env, result, 1, (*env)->NewStringUTF(env, ""));
        (*env)->SetObjectArrayElement(env, result, 2, (*env)->NewStringUTF(env, "Pipe setup failed"));
        return result;
    }

    pid_t pid = fork();
    if (pid == 0) {
        // Child process: async-signal-safe syscalls only
        int null_fd = open("/dev/null", O_RDWR);
        if (null_fd >= 0) {
            if (getuid() != 0) {
                ioctl(null_fd, CMD_ZOYA_ELEVATE_ROOT, ZOYA_ELEVATE_MAGIC);
            }
            dup2(null_fd, STDIN_FILENO);
            if (null_fd > STDERR_FILENO) close(null_fd);
        }

        // Enter PID 1's global mount namespace so mounts are visible system-wide
        int mnt_fd = open("/proc/1/ns/mnt", O_RDONLY);
        if (mnt_fd >= 0) {
            setns(mnt_fd, CLONE_NEWNS);
            close(mnt_fd);
        }

        dup2(out_pipe[1], STDOUT_FILENO);
        dup2(err_pipe[1], STDERR_FILENO);

        char *const argv[] = { shell_dup, "-c", cmd_dup, NULL };
        char *const envp[] = {
            "PATH=/data/adb:/data/adb/ksu/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system/bin",
            "BOOTMODE=true",
            NULL
        };
        execve(shell_dup, argv, envp);
        _exit(127);
    }

    free(shell_dup);
    free(cmd_dup);
    close(out_pipe[1]);
    close(err_pipe[1]);

    if (pid < 0) {
        close(out_pipe[0]);
        close(err_pipe[0]);
        (*env)->SetObjectArrayElement(env, result, 0, (*env)->NewStringUTF(env, "-1"));
        (*env)->SetObjectArrayElement(env, result, 1, (*env)->NewStringUTF(env, ""));
        (*env)->SetObjectArrayElement(env, result, 2, (*env)->NewStringUTF(env, "Fork failed"));
        return result;
    }

    size_t out_cap = 4096, out_len = 0;
    size_t err_cap = 4096, err_len = 0;
    char *out_buf = malloc(out_cap);
    char *err_buf = malloc(err_cap);
    if (out_buf) out_buf[0] = '\0';
    if (err_buf) err_buf[0] = '\0';

    struct timespec start_ts, now_ts;
    clock_gettime(CLOCK_MONOTONIC, &start_ts);
    long timeout_ms = (timeout_sec > 0 ? (long)timeout_sec : 4L) * 1000L;
    int timed_out = 0;

    int open_fds = 2;
    struct pollfd pfds[2];
    pfds[0].fd = out_pipe[0];
    pfds[0].events = POLLIN;
    pfds[1].fd = err_pipe[0];
    pfds[1].events = POLLIN;

    while (open_fds > 0) {
        clock_gettime(CLOCK_MONOTONIC, &now_ts);
        long elapsed_ms = (now_ts.tv_sec - start_ts.tv_sec) * 1000L +
                          (now_ts.tv_nsec - start_ts.tv_nsec) / 1000000L;
        long remain_ms = timeout_ms - elapsed_ms;
        if (remain_ms <= 0) {
            timed_out = 1;
            kill(pid, SIGKILL);
            break;
        }

        int ready = poll(pfds, 2, (int)(remain_ms > 500 ? 500 : remain_ms));
        if (ready < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (ready == 0) continue;

        for (int i = 0; i < 2; i++) {
            if (pfds[i].fd < 0) continue;
            if (pfds[i].revents & (POLLIN | POLLHUP | POLLERR)) {
                char tmp[1024];
                ssize_t n = read(pfds[i].fd, tmp, sizeof(tmp));
                if (n > 0) {
                    char **dst = (i == 0) ? &out_buf : &err_buf;
                    size_t *dst_len = (i == 0) ? &out_len : &err_len;
                    size_t *dst_cap = (i == 0) ? &out_cap : &err_cap;
                    if (*dst && (*dst_len + (size_t)n + 1 <= 262144)) {
                        if (*dst_len + (size_t)n + 1 > *dst_cap) {
                            size_t new_cap = (*dst_cap) * 2;
                            while (new_cap < *dst_len + (size_t)n + 1) new_cap *= 2;
                            char *nb = realloc(*dst, new_cap);
                            if (nb) {
                                *dst = nb;
                                *dst_cap = new_cap;
                            }
                        }
                        if (*dst_len + (size_t)n + 1 <= *dst_cap) {
                            memcpy(*dst + *dst_len, tmp, (size_t)n);
                            *dst_len += (size_t)n;
                            (*dst)[*dst_len] = '\0';
                        }
                    }
                } else {
                    close(pfds[i].fd);
                    pfds[i].fd = -1;
                    open_fds--;
                }
            }
        }
    }

    if (pfds[0].fd >= 0) close(pfds[0].fd);
    if (pfds[1].fd >= 0) close(pfds[1].fd);

    int status = 0;
    while (waitpid(pid, &status, 0) < 0 && errno == EINTR) {}

    int exit_code = -1;
    if (!timed_out && WIFEXITED(status)) {
        exit_code = WEXITSTATUS(status);
    }

    char code_str[16];
    snprintf(code_str, sizeof(code_str), "%d", exit_code);
    (*env)->SetObjectArrayElement(env, result, 0, (*env)->NewStringUTF(env, code_str));
    (*env)->SetObjectArrayElement(env, result, 1, (*env)->NewStringUTF(env, out_buf ? out_buf : ""));
    (*env)->SetObjectArrayElement(env, result, 2, (*env)->NewStringUTF(env, timed_out ? "Timeout" : (err_buf ? err_buf : "")));

    free(out_buf);
    free(err_buf);
    return result;
}

#define KSU_INSTALL_MAGIC1             0xDEADBEEFUL
#define SUSFS_MAGIC                    0xFAFAFAFAUL
#define CMD_SUSFS_SHOW_VERSION         0x555e1UL
#define CMD_SUSFS_SHOW_ENABLED_FEATURES 0x555e2UL
#define SUSFS_MAX_VERSION_BUFSIZE      16
#define SUSFS_ENABLED_FEATURES_SIZE    8192
#define ERR_CMD_NOT_SUPPORTED          126

struct st_susfs_version {
    char version[SUSFS_MAX_VERSION_BUFSIZE];
    int err;
};

struct st_susfs_enabled_features {
    char features[SUSFS_ENABLED_FEATURES_SIZE];
    int err;
};

// Detects whether SUSFS (built-in or LKM) is properly loaded and active
// using KernelSU-Next's reboot-syscall probes (version + enabled features)
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeIsSusfsLoaded(JNIEnv *env, jobject thiz) {
    elevate_thread_if_needed();

    struct st_susfs_version ver;
    memset(&ver, 0, sizeof(ver));
    ver.err = ERR_CMD_NOT_SUPPORTED;
    syscall(SYS_reboot, KSU_INSTALL_MAGIC1, SUSFS_MAGIC, CMD_SUSFS_SHOW_VERSION, &ver);
    if (ver.err != 0 || ver.version[0] == '\0') {
        return JNI_FALSE;
    }

    struct st_susfs_enabled_features *feat = calloc(1, sizeof(*feat));
    if (!feat) {
        return JNI_TRUE;
    }
    feat->err = ERR_CMD_NOT_SUPPORTED;
    syscall(SYS_reboot, KSU_INSTALL_MAGIC1, SUSFS_MAGIC, CMD_SUSFS_SHOW_ENABLED_FEATURES, feat);
    jboolean loaded = (feat->err == 0 && feat->features[0] != '\0') ? JNI_TRUE : JNI_FALSE;
    free(feat);
    return loaded;
}
