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

#include <android/log.h>
#include <jni.h>
#include <pthread.h>
#include <stdlib.h>

#include "zoya_common.h"

#define LOG_TAG "ZoyaKernelIoctl"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

#define CMD_ZOYA_MANAGER_VERSION 0x5A564552

static const char *const ZOYA_STORAGE_FILES[] = {
    "zoya_thermal", "touch_boost", "qos_audio_tweaks", "off_screen_powersave",
    "cpuset_tweaks", "init_boot_performance", "zram_tweaks", "swappiness_tuner",
    "swappiness", "gov_enforcer", "governor", "perf_profile",
    "charge_stop", "charge_auto_stop", "charge_stop_threshold"
};
#define ZOYA_STORAGE_COUNT ((int)(sizeof(ZOYA_STORAGE_FILES) / sizeof(ZOYA_STORAGE_FILES[0])))

// Probe whether the kernel supports ZoyaKernel IOCTL without altering thread credentials
static int probe_kernel_has_zoya(void) {
    int fd = open("/dev/null", O_RDWR);
    if (fd < 0) return 0;
    errno = 0;
    int ret = ioctl(fd, CMD_ZOYA_ELEVATE_ROOT, 0ULL);
    int err = errno;
    close(fd);
    return (ret == -EINVAL || err == EINVAL || ret == -EFAULT || err == EFAULT) ? 1 : 0;
}

JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeElevateThread(JNIEnv *env, jobject thiz) {
    return (zoya_elevate_thread() == 0) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeKillStaleInstances(JNIEnv *env, jobject thiz) {
    // No-op kept for JNI compatibility
    (void)env;
    (void)thiz;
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
    return (zoya_elevate_thread() == 0) ? JNI_TRUE : JNI_FALSE;
}

struct proc_read_ctx {
    const char *path;
    char buf[512];
    ssize_t n;
};

static void *proc_read_worker(void *arg) {
    struct proc_read_ctx *ctx = (struct proc_read_ctx *)arg;
    zoya_elevate_thread();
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
        zoya_elevate_thread();
        fd = open(path, O_RDONLY);
        if (fd >= 0) {
            ssize_t n = read(fd, out_buf, max_len - 1);
            close(fd);
            if (n > 0) return n;
        }
    } else {
        // Spawn a worker pthread when called from the UI thread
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

JNIEXPORT jstring JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeReadManagerVersion(JNIEnv *env, jobject thiz) {
    int fd = open("/dev/null", O_RDWR);
    if (fd < 0) return NULL;

    char buf[32] = {0};
    int ret = ioctl(fd, CMD_ZOYA_MANAGER_VERSION, buf);
    close(fd);
    if (ret != 0 || buf[0] == '\0') return NULL;

    return (*env)->NewStringUTF(env, buf);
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

    zoya_elevate_thread();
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
    jstring gov_enforcer, jstring governor, jstring perf_profile,
    jstring charge_stop, jstring charge_auto_stop, jstring charge_stop_threshold) {

    jstring jvals[ZOYA_STORAGE_COUNT] = {
        zoya_thermal, touch_boost, qos_audio_tweaks, off_screen_powersave,
        cpuset_tweaks, init_boot_performance, zram_tweaks, swappiness_tuner,
        swappiness, gov_enforcer, governor, perf_profile,
        charge_stop, charge_auto_stop, charge_stop_threshold
    };
    const char *defaults[ZOYA_STORAGE_COUNT] = {
        "1", "1", "1", "1", "1", "1", "1", "1", "30", "1", "schedutil", "custom",
        "0", "0", "80"
    };
    const char *cvals[ZOYA_STORAGE_COUNT];

    for (int i = 0; i < ZOYA_STORAGE_COUNT; i++) {
        cvals[i] = jvals[i] ? (*env)->GetStringUTFChars(env, jvals[i], NULL) : defaults[i];
    }

    zoya_elevate_thread();
    mkdir("/data/ZoyaKernel", 0755);
    chmod("/data/ZoyaKernel", 0755);

    int direct_ok = 1;
    for (int i = 0; i < ZOYA_STORAGE_COUNT; i++) {
        char path[256];
        snprintf(path, sizeof(path), "/data/ZoyaKernel/%s", ZOYA_STORAGE_FILES[i]);
        int fd = open(path, O_WRONLY | O_CREAT | O_TRUNC, 0644);
        if (fd >= 0) {
            write(fd, cvals[i], strlen(cvals[i]));
            close(fd);
            chmod(path, 0644);
        } else {
            direct_ok = 0;
            break;
        }
    }

    for (int i = 0; i < ZOYA_STORAGE_COUNT; i++) {
        if (jvals[i]) (*env)->ReleaseStringUTFChars(env, jvals[i], cvals[i]);
    }

    return direct_ok ? JNI_TRUE : JNI_FALSE;
}

// Reads configuration files directly from /data/ZoyaKernel/
JNIEXPORT jstring JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeReadStorage(JNIEnv *env, jobject thiz) {
    zoya_elevate_thread();
    char buf[2048] = {0};
    int found_any = 0;

    for (int i = 0; i < ZOYA_STORAGE_COUNT; i++) {
        char path[256];
        snprintf(path, sizeof(path), "/data/ZoyaKernel/%s", ZOYA_STORAGE_FILES[i]);
        int fd = open(path, O_RDONLY);
        if (fd >= 0) {
            char val[64] = {0};
            ssize_t n = read(fd, val, sizeof(val) - 1);
            close(fd);
            if (n > 0) {
                val[n] = '\0';
                char line[128];
                snprintf(line, sizeof(line), "%s=%s\n", ZOYA_STORAGE_FILES[i], val);
                strlcat(buf, line, sizeof(buf));
                found_any = 1;
            }
        }
    }

    return found_any ? (*env)->NewStringUTF(env, buf) : NULL;
}

// Deletes /data/ZoyaKernel and all files inside it
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeResetStorage(JNIEnv *env, jobject thiz) {
    zoya_elevate_thread();
    return (zoya_remove_recursive("/data/ZoyaKernel") == 0) ? JNI_TRUE : JNI_FALSE;
}
