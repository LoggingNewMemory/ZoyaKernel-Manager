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

#ifndef ZOYA_COMMON_H
#define ZOYA_COMMON_H

#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <stdio.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <unistd.h>

#define CMD_ZOYA_ELEVATE_ROOT 0x53554901
#define ZOYA_ELEVATE_MAGIC    0x4B414E4153550000ULL

/*
 * Elevates the calling background thread to root via ZoyaKernel IOCTL.
 * Refuses to elevate the main UI thread (gettid() == getpid()) to prevent
 * UID mismatches with Android's InputMethodManager / WindowManager.
 */
static inline int zoya_elevate_thread(void) {
    if (getuid() == 0) return 0;
    if (gettid() == getpid()) return -1;

    int fd = open("/dev/null", O_RDWR);
    if (fd < 0) return -1;
    int ret = ioctl(fd, CMD_ZOYA_ELEVATE_ROOT, ZOYA_ELEVATE_MAGIC);
    close(fd);
    return ret;
}

/* Recursively removes a file, symlink, or directory tree (rm -rf equivalent). */
static inline int zoya_remove_recursive(const char *path) {
    struct stat st;
    if (lstat(path, &st) != 0) {
        return (errno == ENOENT) ? 0 : -1;
    }

    if (S_ISDIR(st.st_mode)) {
        DIR *d = opendir(path);
        if (!d) return -1;

        struct dirent *ent;
        int ret = 0;
        while ((ent = readdir(d)) != NULL) {
            if (strcmp(ent->d_name, ".") == 0 || strcmp(ent->d_name, "..") == 0) {
                continue;
            }
            char child[1024];
            snprintf(child, sizeof(child), "%s/%s", path, ent->d_name);
            if (zoya_remove_recursive(child) != 0) {
                ret = -1;
            }
        }
        closedir(d);
        if (rmdir(path) != 0 && errno != ENOENT) {
            ret = -1;
        }
        return ret;
    }

    return (unlink(path) == 0 || errno == ENOENT) ? 0 : -1;
}

#endif /* ZOYA_COMMON_H */
