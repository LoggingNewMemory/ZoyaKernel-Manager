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

package kana.wesley.yamada.zoyakernel.manager

data class ZoyaKernelConfig(
    val zoyaThermal: Boolean = true,
    val kanaBoost: Boolean = true,
    val performanceMode: String = "Balanced",
    val zoyaAudioQos: Boolean = true,
    val zoyaSleep: Boolean = true,
    val zoyaCpuset: Boolean = true,
    val zoyaBoot: Boolean = true,
    val zoyaZram: Boolean = true,
    val zoyaSwappinessEnabled: Boolean = true,
    val zoyaSwappinessVal: Float = 30f,
    val govEnforcerEnabled: Boolean = true,
    val enforcedGovernor: String = "schedutil"
) {
    val yamadaBoost: Boolean get() = kanaBoost
}

data class InstalledModuleInfo(
    val id: String,
    val name: String,
    val version: String = "",
    val versionCode: Int = 0,
    val author: String = "",
    val description: String = "",
    val enabled: Boolean = true,
    val remove: Boolean = false
)

object ZoyaKernelIoctl {
    init {
        try {
            System.loadLibrary("zoyakernel_ioctl")
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    external fun nativeSendIoctl(cmd: Long, arg: Long): Int
    external fun nativeRunSuCommand(cmd: String): Int
    external fun hasNativeRoot(): Boolean
    external fun nativeElevateThread(): Boolean
    external fun nativeReadProcVersion(): String?
    external fun nativeReadManagerVersion(): String?
    external fun nativeKillStaleInstances()
    external fun nativeWriteFeature(name: String, value: String): Boolean
    external fun nativeWriteStorage(
        zoya_thermal: String,
        touchBoost: String,
        zoyaAudioQos: String,
        zoyaSleep: String,
        zoya_cpuset: String,
        zoya_boot: String,
        zoya_zram: String,
        zoya_swappiness: String,
        swappiness: String,
        govEnforcer: String,
        governor: String
    ): Boolean
    external fun nativeReadStorage(): String?
    external fun nativeGetInstalledModules(): String?
    external fun nativeGetAvailableGovernors(): String?
    external fun nativeGetCurrentGovernor(): String?
    external fun nativeSetGovernor(gov: String): Boolean

    fun sendIoctl(cmd: Long, arg: Long): Int {
        return try {
            nativeSendIoctl(cmd, arg)
        } catch (e: Throwable) {
            android.util.Log.e("ZoyaKernelIoctl", "sendIoctl failed for cmd $cmd", e)
            -1
        }
    }

    fun killStaleInstances() {
        ioExecutor.execute {
            try {
                nativeKillStaleInstances()
            } catch (e: Throwable) {
                // Ignore
            }
        }
    }

    fun readProcVersion(): String? {
        return try {
            nativeReadProcVersion()
        } catch (e: Throwable) {
            null
        }
    }

    fun readManagerVersion(): String? {
        return try {
            nativeReadManagerVersion()
        } catch (e: Throwable) {
            null
        }
    }

    var cachedConfig: ZoyaKernelConfig = ZoyaKernelConfig()
    var isLoaded: Boolean = false

    @Volatile
    private var nativeRootAvailable: Boolean? = null

    fun isNativeRootSupported(): Boolean {
        nativeRootAvailable?.let { return it }
        return synchronized(this) {
            nativeRootAvailable?.let { return it }
            val supported = try {
                hasNativeRoot()
            } catch (e: Throwable) {
                false
            }
            nativeRootAvailable = supported
            supported
        }
    }

    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    const val CMD_ZOYA_THERMAL = 0x392C8989L
    const val CMD_KANA_TOUCH_BOOST_DISABLE = 0x7A1F2C3BL
    const val CMD_KANA_TOUCH_BOOST_BALANCED = 0x5C3E8A1DL
    const val CMD_KANA_TOUCH_BOOST_GAMING = 0x3B9C4E2FL
    const val CMD_ZOYA_AUDIO_QOS = 0x1281817AL
    const val CMD_ZOYA_SLEEP = 0x11EAF5CBL
    const val CMD_ZOYA_SWAP = 0x1B3FB033L
    const val CMD_ZOYA_CPUSET = 0x2FC6501BL
    const val CMD_ZOYA_BOOT = 0x27B55B18L
    const val CMD_ZOYA_ZRAM = 0x3E8B1A4CL
    const val CMD_GOV_ENFORCER = 0x474F5601L
    const val CMD_ZOYA_ELEVATE_ROOT = 0x53554901L
    const val ZOYA_ELEVATE_MAGIC = 0x4B414E4153550000L

    private val DEFAULT_ENV = arrayOf(
        "PATH=/data/adb:/data/adb/ksu/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system/bin",
        "BOOTMODE=true"
    )

    private fun executeProcess(shell: String, cmd: String, timeoutSec: Long = 4): Pair<Int, Pair<String, String>> {
        return try {
            try {
                nativeElevateThread()
            } catch (e: Throwable) {
                // Ignore if JNI not loaded
            }
            val shellPath = if (shell == "sh") "/system/bin/sh" else shell
            val process = Runtime.getRuntime().exec(arrayOf(shellPath, "-c", cmd), DEFAULT_ENV)
            try {
                process.outputStream.close()
            } catch (e: Exception) {
                // Ignore
            }

            var outStr = ""
            var errStr = ""
            val outThread = Thread {
                try {
                    outStr = process.inputStream.bufferedReader().readText()
                } catch (e: Exception) {
                    outStr = ""
                }
            }
            val errThread = Thread {
                try {
                    errStr = process.errorStream.bufferedReader().readText()
                } catch (e: Exception) {
                    errStr = ""
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(timeoutSec, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                try { outThread.interrupt() } catch (e: Exception) {}
                try { errThread.interrupt() } catch (e: Exception) {}
                return Pair(-1, Pair("", "Timeout"))
            }

            try { outThread.join(500) } catch (e: Exception) {}
            try { errThread.join(500) } catch (e: Exception) {}
            Pair(process.exitValue(), Pair(outStr, errStr))
        } catch (e: Exception) {
            Pair(-1, Pair("", e.message ?: "Execution error"))
        }
    }

    fun runCommand(cmd: String): Boolean {
        val res = executeProcess("sh", cmd, 4)
        return res.first == 0
    }

    fun runSuCommand(cmd: String): Boolean {
        return try {
            val ret = nativeRunSuCommand(cmd)
            if (ret == 0) true else runCommand(cmd)
        } catch (e: Throwable) {
            runCommand(cmd)
        }
    }

    fun rebootDevice() {
        try {
            runCommand("/system/bin/reboot")
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    fun runCommandWithOutput(cmd: String): List<String> {
        val res = executeProcess("sh", cmd, 4)
        if (res.second.first.isNotEmpty()) {
            return res.second.first.lines()
        }
        return emptyList()
    }

    fun runTerminalCommand(cmd: String): String {
        val res = executeProcess("sh", cmd, 10)
        val out = res.second.first
        val err = res.second.second
        if (res.first == 0 || out.isNotEmpty()) {
            val combined = (out + if (err.isNotEmpty()) "\n$err" else "").trim()
            return combined.ifEmpty { "(Command completed with no output)" }
        }
        if (err.isNotEmpty()) {
            return err.trim()
        }
        if (res.first == 0) return "(Command completed with no output)"
        return "Exit code: ${res.first}"
    }

    private fun updateCache(name: String, value: String) {
        cachedConfig = when (name) {
            "zoya_thermal" -> cachedConfig.copy(zoyaThermal = value != "0")
            "touch_boost" -> {
                val mode = when (value) {
                    "2" -> "Gaming"
                    "1" -> "Balanced"
                    else -> cachedConfig.performanceMode
                }
                cachedConfig.copy(kanaBoost = value != "0", performanceMode = mode)
            }
            "zoya_audio_qos" -> cachedConfig.copy(zoyaAudioQos = value != "0")
            "zoya_sleep" -> cachedConfig.copy(zoyaSleep = value != "0")
            "zoya_cpuset" -> cachedConfig.copy(zoyaCpuset = value != "0")
            "zoya_boot" -> cachedConfig.copy(zoyaBoot = value == "1")
            "zoya_zram" -> cachedConfig.copy(zoyaZram = value != "0")
            "zoya_swappiness" -> cachedConfig.copy(zoyaSwappinessEnabled = value != "0")
            "swappiness" -> cachedConfig.copy(zoyaSwappinessVal = value.toFloatOrNull()?.coerceIn(10f, 100f) ?: 30f)
            "gov_enforcer" -> cachedConfig.copy(govEnforcerEnabled = value != "0")
            "governor" -> cachedConfig.copy(enforcedGovernor = value.trim())
            else -> cachedConfig
        }
    }

    // Immediately writes a single feature file to /data/ZoyaKernel/<feature>
    fun writeFeature(name: String, value: String) {
        updateCache(name, value)
        ioExecutor.execute {
            try {
                var written = false
                if (isNativeRootSupported()) {
                    written = nativeWriteFeature(name, value)
                }
                if (!written) {
                    runCommand("mkdir -p /data/ZoyaKernel && echo -n $value > /data/ZoyaKernel/$name && chmod 755 /data/ZoyaKernel && chmod 644 /data/ZoyaKernel/$name")
                }
            } catch (e: Throwable) {
                android.util.Log.e("ZoyaKernelIoctl", "Error writing feature $name", e)
            }
        }
    }

    private fun doWriteStorage(config: ZoyaKernelConfig) {
        val zoyaThermalVal = if (config.zoyaThermal) "1" else "0"
        val touchBoostVal = if (!config.kanaBoost) "0" else if (config.performanceMode == "Gaming") "2" else "1"
        val zoyaAudioQosVal = if (config.zoyaAudioQos) "1" else "0"
        val zoyaSleepVal = if (config.zoyaSleep) "1" else "0"
        val zoyaCpusetVal = if (config.zoyaCpuset) "1" else "0"
        val zoyaBootVal = if (config.zoyaBoot) "1" else "0"
        val zoyaZramVal = if (config.zoyaZram) "1" else "0"
        val zoyaSwappinessFlag = if (config.zoyaSwappinessEnabled) "1" else "0"
        val swappinessVal = if (config.zoyaSwappinessEnabled) config.zoyaSwappinessVal.toInt().toString() else "30"
        val govEnforcerVal = if (config.govEnforcerEnabled) "1" else "0"
        val governorVal = if (config.enforcedGovernor.isNotBlank()) config.enforcedGovernor.trim() else "schedutil"

        var written = false
        if (isNativeRootSupported()) {
            written = nativeWriteStorage(
                zoya_thermal = zoyaThermalVal,
                touchBoost = touchBoostVal,
                zoyaAudioQos = zoyaAudioQosVal,
                zoyaSleep = zoyaSleepVal,
                zoya_cpuset = zoyaCpusetVal,
                zoya_boot = zoyaBootVal,
                zoya_zram = zoyaZramVal,
                zoya_swappiness = zoyaSwappinessFlag,
                swappiness = swappinessVal,
                govEnforcer = govEnforcerVal,
                governor = governorVal
            )
        }

        // Fallback to shell command if direct C write was not used or failed
        if (!written) {
            val cmd = "mkdir -p /data/ZoyaKernel && " +
                    "echo -n $zoyaCpusetVal > /data/ZoyaKernel/zoya_cpuset && " +
                    "echo -n $zoyaBootVal > /data/ZoyaKernel/zoya_boot && " +
                    "echo -n $zoyaZramVal > /data/ZoyaKernel/zoya_zram && " +
                    "echo -n $zoyaSwappinessFlag > /data/ZoyaKernel/zoya_swappiness && " +
                    "echo -n $swappinessVal > /data/ZoyaKernel/swappiness && " +
                    "echo -n $zoyaAudioQosVal > /data/ZoyaKernel/zoya_audio_qos && " +
                    "echo -n $touchBoostVal > /data/ZoyaKernel/touch_boost && " +
                    "echo -n $zoyaSleepVal > /data/ZoyaKernel/zoya_sleep && " +
                    "echo -n $zoyaThermalVal > /data/ZoyaKernel/zoya_thermal && " +
                    "echo -n $govEnforcerVal > /data/ZoyaKernel/gov_enforcer && " +
                    "echo -n $governorVal > /data/ZoyaKernel/governor && " +
                    "chmod 755 /data/ZoyaKernel && chmod 644 /data/ZoyaKernel/*"

            runCommand(cmd)
        }
    }

    private fun doReadStorage(): ZoyaKernelConfig {
        val map = mutableMapOf<String, String>()

        // 1. First priority: direct C filesystem read from /data/ZoyaKernel/
        try {
            if (isNativeRootSupported()) {
                val output = nativeReadStorage()
                if (!output.isNullOrEmpty()) {
                    output.lines().forEach { line ->
                        val parts = line.split("=", limit = 2)
                        if (parts.size == 2) {
                            map[parts[0].trim()] = parts[1].trim()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 2. Fallback to shell command if direct C read returned empty
        if (map.isEmpty()) {
            try {
                val cmd = "for f in zoya_thermal touch_boost zoya_audio_qos zoya_sleep zoya_cpuset zoya_boot zoya_zram zoya_swappiness swappiness gov_enforcer governor; do if [ -f /data/ZoyaKernel/\$f ]; then echo \"\$f=\$(cat /data/ZoyaKernel/\$f)\"; fi; done"
                val lines = runCommandWithOutput(cmd)
                lines.forEach { line ->
                    val parts = line.split("=", limit = 2)
                    if (parts.size == 2) {
                        map[parts[0].trim()] = parts[1].trim()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // If files exist in /data/ZoyaKernel/, update state accurately from disk
        if (map.isNotEmpty()) {
            val touchBoost = map["touch_boost"]
            val kanaBoost = if (touchBoost != null) touchBoost != "0" else cachedConfig.kanaBoost
            val performanceMode = if (touchBoost == "2") "Gaming" else if (touchBoost == "1") "Balanced" else cachedConfig.performanceMode

            val config = ZoyaKernelConfig(
                zoyaThermal = if (map.containsKey("zoya_thermal")) map["zoya_thermal"] != "0" else cachedConfig.zoyaThermal,
                kanaBoost = kanaBoost,
                performanceMode = performanceMode,
                zoyaAudioQos = if (map.containsKey("zoya_audio_qos")) map["zoya_audio_qos"] != "0" else cachedConfig.zoyaAudioQos,
                zoyaSleep = if (map.containsKey("zoya_sleep")) map["zoya_sleep"] != "0" else cachedConfig.zoyaSleep,
                zoyaCpuset = if (map.containsKey("zoya_cpuset")) map["zoya_cpuset"] != "0" else cachedConfig.zoyaCpuset,
                zoyaBoot = if (map.containsKey("zoya_boot")) map["zoya_boot"] == "1" else cachedConfig.zoyaBoot,
                zoyaZram = if (map.containsKey("zoya_zram")) map["zoya_zram"] != "0" else cachedConfig.zoyaZram,
                zoyaSwappinessEnabled = if (map.containsKey("zoya_swappiness")) map["zoya_swappiness"] != "0" else cachedConfig.zoyaSwappinessEnabled,
                zoyaSwappinessVal = map["swappiness"]?.toFloatOrNull()?.coerceIn(10f, 100f) ?: cachedConfig.zoyaSwappinessVal,
                govEnforcerEnabled = if (map.containsKey("gov_enforcer")) map["gov_enforcer"] != "0" else cachedConfig.govEnforcerEnabled,
                enforcedGovernor = map["governor"]?.trim()?.ifBlank { null } ?: cachedConfig.enforcedGovernor
            )
            cachedConfig = config
            isLoaded = true
            return config
        }

        // If map is empty, do NOT overwrite disk with default configs!
        // Return existing cachedConfig to preserve user settings.
        return cachedConfig
    }

    fun readStorage(): ZoyaKernelConfig {
        if (isLoaded) return cachedConfig
        return try {
            doReadStorage()
        } catch (e: Exception) {
            cachedConfig
        }
    }

    fun syncStorage(config: ZoyaKernelConfig) {
        cachedConfig = config
        ioExecutor.execute {
            try {
                doWriteStorage(config)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun applyAllSettings(context: android.content.Context? = null) {
        Thread {
            val config = readStorage()
            sendIoctl(CMD_ZOYA_THERMAL, if (config.zoyaThermal) 1L else 0L)
            if (config.kanaBoost) {
                if (config.performanceMode == "Gaming") {
                    sendIoctl(CMD_KANA_TOUCH_BOOST_GAMING, 1L)
                } else {
                    sendIoctl(CMD_KANA_TOUCH_BOOST_BALANCED, 1L)
                }
            } else {
                sendIoctl(CMD_KANA_TOUCH_BOOST_DISABLE, 1L)
            }
            sendIoctl(CMD_ZOYA_AUDIO_QOS, if (config.zoyaAudioQos) 1L else 0L)
            sendIoctl(CMD_ZOYA_SLEEP, if (config.zoyaSleep) 1L else 0L)
            sendIoctl(CMD_ZOYA_CPUSET, if (config.zoyaCpuset) 1L else 0L)
            sendIoctl(CMD_ZOYA_BOOT, if (config.zoyaBoot) 1L else 0L)
            sendIoctl(CMD_ZOYA_ZRAM, if (config.zoyaZram) 1L else 0L)
            if (config.zoyaSwappinessEnabled) {
                sendIoctl(CMD_ZOYA_SWAP, config.zoyaSwappinessVal.toLong())
            } else {
                sendIoctl(CMD_ZOYA_SWAP, 30L)
            }
            sendIoctl(CMD_GOV_ENFORCER, if (config.govEnforcerEnabled) 1L else 0L)
            if (config.govEnforcerEnabled && config.enforcedGovernor.isNotBlank()) {
                applyGovernor(config.enforcedGovernor)
            }
        }.start()
    }

    fun applyGovernor(gov: String) {
        val cleanGov = gov.trim()
        if (cleanGov.isEmpty()) return
        ioExecutor.execute {
            try {
                nativeSetGovernor(cleanGov)
            } catch (e: Throwable) {
                android.util.Log.e("ZoyaKernelIoctl", "Error setting governor $cleanGov", e)
            }
        }
    }

    fun getAvailableGovernors(): List<String> {
        val raw = try {
            nativeGetAvailableGovernors()
        } catch (e: Throwable) {
            null
        }
        return raw?.trim()?.split("\\s+".toRegex())?.filter { it.isNotBlank() } ?: emptyList()
    }

    fun getCurrentGovernor(): String? {
        return try {
            nativeGetCurrentGovernor()
        } catch (e: Throwable) {
            null
        }
    }

    fun parseModuleDump(raw: String): List<InstalledModuleInfo> {
        val modules = mutableListOf<InstalledModuleInfo>()
        val blocks = raw.split("[MODULE]").map { it.trim() }.filter { it.isNotEmpty() }
        for (block in blocks) {
            var dirName = ""
            var disabled = false
            var remove = false
            val props = mutableMapOf<String, String>()

            block.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
                val eqIdx = trimmed.indexOf('=')
                if (eqIdx != -1) {
                    val key = trimmed.substring(0, eqIdx).trim()
                    val value = trimmed.substring(eqIdx + 1).trim()
                    when (key) {
                        "dir" -> dirName = value
                        "disabled" -> disabled = (value == "1" || value.equals("true", ignoreCase = true))
                        "remove" -> remove = (value == "1" || value.equals("true", ignoreCase = true))
                        else -> props[key] = value
                    }
                }
            }

            val id = props["id"]?.ifBlank { null } ?: dirName
            if (id.isNotEmpty()) {
                modules.add(
                    InstalledModuleInfo(
                        id = id,
                        name = props["name"]?.ifBlank { null } ?: id,
                        version = props["version"] ?: "",
                        versionCode = props["versionCode"]?.toIntOrNull() ?: 0,
                        author = props["author"] ?: "",
                        description = props["description"] ?: "",
                        enabled = !disabled,
                        remove = remove
                    )
                )
            }
        }
        return modules
    }

    fun getInstalledModules(): List<InstalledModuleInfo> {
        return try {
            val raw = nativeGetInstalledModules()
            if (!raw.isNullOrBlank()) {
                parseModuleDump(raw)
            } else {
                emptyList()
            }
        } catch (e: Throwable) {
            android.util.Log.e("ZoyaKernelIoctl", "nativeGetInstalledModules failed", e)
            emptyList()
        }
    }
}
