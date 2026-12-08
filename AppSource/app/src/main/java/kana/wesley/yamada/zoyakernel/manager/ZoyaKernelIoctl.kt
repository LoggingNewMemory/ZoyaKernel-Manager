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
    val qosAudioTweaks: Boolean = true,
    val offScreenPowersave: Boolean = true,
    val cpusetTweaks: Boolean = true,
    val initBootPerformance: Boolean = true,
    val zramTweaks: Boolean = true,
    val swappinessTunerEnabled: Boolean = true,
    val swappinessTunerVal: Float = 30f,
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
    external fun hasNativeRoot(): Boolean
    external fun nativeElevateThread(): Boolean
    external fun nativeReadProcVersion(): String?
    external fun nativeReadManagerVersion(): String?
    external fun nativeKillStaleInstances()
    external fun nativeWriteFeature(name: String, value: String): Boolean
    external fun nativeWriteStorage(
        zoya_thermal: String,
        touchBoost: String,
        qosAudioTweaks: String,
        offScreenPowersave: String,
        cpusetTweaks: String,
        initBootPerformance: String,
        zramTweaks: String,
        swappinessTuner: String,
        swappiness: String,
        govEnforcer: String,
        governor: String
    ): Boolean
    external fun nativeReadStorage(): String?
    external fun nativeResetStorage(): Boolean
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
    const val CMD_QOS_AUDIO_TWEAKS = 0x1281817AL
    const val CMD_OFF_SCREEN_POWERSAVE = 0x11EAF5CBL
    const val CMD_SWAPPINESS_TUNER = 0x1B3FB033L
    const val CMD_CPUSET_TWEAKS = 0x2FC6501BL
    const val CMD_INIT_BOOT_PERFORMANCE = 0x27B55B18L
    const val CMD_ZRAM_TWEAKS = 0x3E8B1A4CL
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
            "qos_audio_tweaks" -> cachedConfig.copy(qosAudioTweaks = value != "0")
            "off_screen_powersave" -> cachedConfig.copy(offScreenPowersave = value != "0")
            "cpuset_tweaks" -> cachedConfig.copy(cpusetTweaks = value != "0")
            "init_boot_performance" -> cachedConfig.copy(initBootPerformance = value == "1")
            "zram_tweaks" -> cachedConfig.copy(zramTweaks = value != "0")
            "swappiness_tuner" -> cachedConfig.copy(swappinessTunerEnabled = value != "0")
            "swappiness" -> cachedConfig.copy(swappinessTunerVal = value.toFloatOrNull()?.coerceIn(10f, 100f) ?: 30f)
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
        val qosAudioTweaksVal = if (config.qosAudioTweaks) "1" else "0"
        val offScreenPowersaveVal = if (config.offScreenPowersave) "1" else "0"
        val cpusetTweaksVal = if (config.cpusetTweaks) "1" else "0"
        val initBootPerfVal = if (config.initBootPerformance) "1" else "0"
        val zramTweaksVal = if (config.zramTweaks) "1" else "0"
        val swappinessTunerFlag = if (config.swappinessTunerEnabled) "1" else "0"
        val swappinessVal = if (config.swappinessTunerEnabled) config.swappinessTunerVal.toInt().toString() else "30"
        val govEnforcerVal = if (config.govEnforcerEnabled) "1" else "0"
        val governorVal = if (config.enforcedGovernor.isNotBlank()) config.enforcedGovernor.trim() else "schedutil"

        var written = false
        if (isNativeRootSupported()) {
            written = nativeWriteStorage(
                zoya_thermal = zoyaThermalVal,
                touchBoost = touchBoostVal,
                qosAudioTweaks = qosAudioTweaksVal,
                offScreenPowersave = offScreenPowersaveVal,
                cpusetTweaks = cpusetTweaksVal,
                initBootPerformance = initBootPerfVal,
                zramTweaks = zramTweaksVal,
                swappinessTuner = swappinessTunerFlag,
                swappiness = swappinessVal,
                govEnforcer = govEnforcerVal,
                governor = governorVal
            )
        }

        // Fallback to shell command if direct C write was not used or failed
        if (!written) {
            val cmd = "mkdir -p /data/ZoyaKernel && " +
                    "echo -n $cpusetTweaksVal > /data/ZoyaKernel/cpuset_tweaks && " +
                    "echo -n $initBootPerfVal > /data/ZoyaKernel/init_boot_performance && " +
                    "echo -n $zramTweaksVal > /data/ZoyaKernel/zram_tweaks && " +
                    "echo -n $swappinessTunerFlag > /data/ZoyaKernel/swappiness_tuner && " +
                    "echo -n $swappinessVal > /data/ZoyaKernel/swappiness && " +
                    "echo -n $qosAudioTweaksVal > /data/ZoyaKernel/qos_audio_tweaks && " +
                    "echo -n $touchBoostVal > /data/ZoyaKernel/touch_boost && " +
                    "echo -n $offScreenPowersaveVal > /data/ZoyaKernel/off_screen_powersave && " +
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
                val cmd = "for f in zoya_thermal touch_boost qos_audio_tweaks off_screen_powersave cpuset_tweaks init_boot_performance zram_tweaks swappiness_tuner swappiness gov_enforcer governor; do if [ -f /data/ZoyaKernel/\$f ]; then echo \"\$f=\$(cat /data/ZoyaKernel/\$f)\"; fi; done"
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
                qosAudioTweaks = if (map.containsKey("qos_audio_tweaks")) map["qos_audio_tweaks"] != "0" else cachedConfig.qosAudioTweaks,
                offScreenPowersave = if (map.containsKey("off_screen_powersave")) map["off_screen_powersave"] != "0" else cachedConfig.offScreenPowersave,
                cpusetTweaks = if (map.containsKey("cpuset_tweaks")) map["cpuset_tweaks"] != "0" else cachedConfig.cpusetTweaks,
                initBootPerformance = if (map.containsKey("init_boot_performance")) map["init_boot_performance"] == "1" else cachedConfig.initBootPerformance,
                zramTweaks = if (map.containsKey("zram_tweaks")) map["zram_tweaks"] != "0" else cachedConfig.zramTweaks,
                swappinessTunerEnabled = if (map.containsKey("swappiness_tuner")) map["swappiness_tuner"] != "0" else cachedConfig.swappinessTunerEnabled,
                swappinessTunerVal = map["swappiness"]?.toFloatOrNull()?.coerceIn(10f, 100f) ?: cachedConfig.swappinessTunerVal,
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

    fun resetStorage() {
        cachedConfig = ZoyaKernelConfig()
        isLoaded = true
        ioExecutor.execute {
            try {
                nativeResetStorage()
            } catch (e: Throwable) {
                android.util.Log.e("ZoyaKernelIoctl", "Error deleting /data/ZoyaKernel", e)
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
            sendIoctl(CMD_QOS_AUDIO_TWEAKS, if (config.qosAudioTweaks) 1L else 0L)
            sendIoctl(CMD_OFF_SCREEN_POWERSAVE, if (config.offScreenPowersave) 1L else 0L)
            sendIoctl(CMD_CPUSET_TWEAKS, if (config.cpusetTweaks) 1L else 0L)
            sendIoctl(CMD_INIT_BOOT_PERFORMANCE, if (config.initBootPerformance) 1L else 0L)
            sendIoctl(CMD_ZRAM_TWEAKS, if (config.zramTweaks) 1L else 0L)
            if (config.swappinessTunerEnabled) {
                sendIoctl(CMD_SWAPPINESS_TUNER, config.swappinessTunerVal.toLong())
            } else {
                sendIoctl(CMD_SWAPPINESS_TUNER, 30L)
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
