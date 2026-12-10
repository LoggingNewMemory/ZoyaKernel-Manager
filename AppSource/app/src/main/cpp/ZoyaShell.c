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
#include <poll.h>
#include <sched.h>
#include <signal.h>
#include <stdlib.h>
#include <sys/wait.h>
#include <time.h>

#include "zoya_common.h"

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
