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

#include <jni.h>
#include <stdlib.h>
#include <sys/syscall.h>

#include "zoya_common.h"

#define KSU_INSTALL_MAGIC1              0xDEADBEEFUL
#define SUSFS_MAGIC                     0xFAFAFAFAUL
#define CMD_SUSFS_SHOW_VERSION          0x555e1UL
#define CMD_SUSFS_SHOW_ENABLED_FEATURES 0x555e2UL
#define SUSFS_MAX_VERSION_BUFSIZE       16
#define SUSFS_ENABLED_FEATURES_SIZE     8192
#define ERR_CMD_NOT_SUPPORTED           126

struct st_susfs_version {
    char version[SUSFS_MAX_VERSION_BUFSIZE];
    int err;
};

struct st_susfs_enabled_features {
    char features[SUSFS_ENABLED_FEATURES_SIZE];
    int err;
};

// Detects whether SUSFS (built-in or LKM) is properly loaded and active
// using KernelSU-Next's reboot-syscall probes (version + enabled features).
JNIEXPORT jboolean JNICALL
Java_kana_wesley_yamada_zoyakernel_manager_ZoyaKernelIoctl_nativeIsSusfsLoaded(JNIEnv *env, jobject thiz) {
    zoya_elevate_thread();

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
