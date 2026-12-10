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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kana.wesley.yamada.zoyakernel.manager.ui.theme.*

@Composable
fun ZoyaKernelSettingsScreen(
    onNavigateBack: () -> Unit = {},
    onNavigateToPerformance: () -> Unit = {}
) {
    BackHandler(onBack = onNavigateBack)
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun showRebootToast() {
        try {
            android.widget.Toast.makeText(context.applicationContext, "Please Reboot to Apply", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            coroutineScope.launch {
                try {
                    snackbarHostState.showSnackbar("Please Reboot to Apply")
                } catch (ignored: Throwable) {}
            }
        }
    }

    var isLoaded by remember { mutableStateOf(ZoyaKernelIoctl.isLoaded) }
    val initialConfig = ZoyaKernelIoctl.cachedConfig
    var zoyaThermal by remember { mutableStateOf(initialConfig.zoyaThermal) }
    var kanaBoost by remember { mutableStateOf(initialConfig.kanaBoost) }
    var performanceMode by remember { mutableStateOf(initialConfig.performanceMode) }
    
    var qosAudioTweaks by remember { mutableStateOf(initialConfig.qosAudioTweaks) }
    var offScreenPowersave by remember { mutableStateOf(initialConfig.offScreenPowersave) }
    var cpusetTweaks by remember { mutableStateOf(initialConfig.cpusetTweaks) }
    var initBootPerformance by remember { mutableStateOf(initialConfig.initBootPerformance) }
    var zramTweaks by remember { mutableStateOf(initialConfig.zramTweaks) }
    var swappinessTunerVal by remember { mutableStateOf(initialConfig.swappinessTunerVal) }
    var swappinessTunerEnabled by remember { mutableStateOf(initialConfig.swappinessTunerEnabled) }
    var govEnforcerEnabled by remember { mutableStateOf(initialConfig.govEnforcerEnabled) }
    var enforcedGovernor by remember { mutableStateOf(initialConfig.enforcedGovernor) }
    var perfProfile by remember { mutableStateOf(PerformanceProfile.fromId(initialConfig.perfProfile)) }
    var availableGovernors by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val config = ZoyaKernelIoctl.readStorage()
            val govs = ZoyaKernelIoctl.getAvailableGovernors()
            val curGov = ZoyaKernelIoctl.getCurrentGovernor()
            withContext(Dispatchers.Main) {
                zoyaThermal = config.zoyaThermal
                kanaBoost = config.kanaBoost
                performanceMode = config.performanceMode
                qosAudioTweaks = config.qosAudioTweaks
                offScreenPowersave = config.offScreenPowersave
                cpusetTweaks = config.cpusetTweaks
                initBootPerformance = config.initBootPerformance
                zramTweaks = config.zramTweaks
                swappinessTunerEnabled = config.swappinessTunerEnabled
                swappinessTunerVal = config.swappinessTunerVal
                govEnforcerEnabled = config.govEnforcerEnabled
                enforcedGovernor = config.enforcedGovernor.ifBlank { curGov ?: "schedutil" }
                perfProfile = PerformanceProfile.fromId(config.perfProfile)
                availableGovernors = govs
                isLoaded = true
            }
        }
    }


    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            // Header
            Column(modifier = Modifier.wrapContentWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_comet),
                        contentDescription = "Comet Icon",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    VerticalDivider(
                        color = Color.White,
                        modifier = Modifier
                            .height(48.dp)
                            .width(1.dp)
                    )
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column {
                        Text(
                            text = "ZoyaKernel Settings",
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Medium,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                        
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color(0xFFE05A67))) { append("Customize ") }
                                withStyle(SpanStyle(color = AccentSand)) { append("ZoyaKernel ") }
                                withStyle(SpanStyle(color = Color.White)) { append("Built-In ") }
                                withStyle(SpanStyle(color = AccentOlive)) { append("Driver") }
                            },
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Light,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            if (perfProfile != PerformanceProfile.CUSTOM) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardDark)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked by Preset",
                            tint = perfProfile.accent,
                            modifier = Modifier.size(36.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Preset Active: ${perfProfile.title}",
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "To customize this, please choose Custom on ZoyaKernel Performance",
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Normal,
                            fontSize = 14.sp,
                            color = TextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = onNavigateToPerformance,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent)
                        ) {
                            Text(
                                text = "Open ZoyaKernel Performance",
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
            // Zoya Thermal Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Zoya Thermal",
                    subtitle = "Spoof temperature to 30 ish",
                    checked = zoyaThermal,
                    onCheckedChange = { 
                        try {
                            zoyaThermal = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_THERMAL, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zoya_thermal", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya Thermal", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Kana Touch Boost Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingToggleItem(
                        title = "Kana Touch Boost",
                        subtitle = "Boosts CPU freq to max on touch",
                        checked = kanaBoost,
                        onCheckedChange = { 
                            try {
                                kanaBoost = it 
                                if (it) {
                                    if (performanceMode == "Gaming") {
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_KANA_TOUCH_BOOST_GAMING, 1L)
                                        ZoyaKernelIoctl.writeFeature("touch_boost", "2")
                                    } else {
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_KANA_TOUCH_BOOST_BALANCED, 1L)
                                        ZoyaKernelIoctl.writeFeature("touch_boost", "1")
                                    }
                                } else {
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_KANA_TOUCH_BOOST_DISABLE, 1L)
                                    ZoyaKernelIoctl.writeFeature("touch_boost", "0")
                                }
                            } catch (e: Throwable) {
                                android.util.Log.e("ZoyaKernelSettings", "Error toggling Touch Boost", e)
                            }
                        }
                    )
                    
                    AnimatedVisibility(visible = kanaBoost) {
                        Column {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = Color.White, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            // Balanced Button
                            Button(
                                onClick = { 
                                    try {
                                        performanceMode = "Balanced" 
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_KANA_TOUCH_BOOST_BALANCED, 1L)
                                        ZoyaKernelIoctl.writeFeature("touch_boost", "1")
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error setting Balanced", e)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (performanceMode == "Balanced") PrimaryAccent else ContainerDark
                                )
                            ) {
                                Text(
                                    text = "Balanced",
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Gaming Button
                            Button(
                                onClick = { 
                                    try {
                                        performanceMode = "Gaming" 
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_KANA_TOUCH_BOOST_GAMING, 1L)
                                        ZoyaKernelIoctl.writeFeature("touch_boost", "2")
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error setting Gaming", e)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (performanceMode == "Gaming") Color(0xFFE05A67) else ContainerDark
                                )
                            ) {
                                Text(
                                    text = "Gaming",
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // QoS Audio Tweaks Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "QoS Audio Tweaks",
                    subtitle = "Boost Audio Priority + PM QoS tuning",
                    checked = qosAudioTweaks,
                    onCheckedChange = { 
                        try {
                            qosAudioTweaks = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_QOS_AUDIO_TWEAKS, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("qos_audio_tweaks", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling QoS Audio Tweaks", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Off Screen Powersave Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Off Screen Powersave",
                    subtitle = "Drops CPU freq to min on screen off",
                    checked = offScreenPowersave,
                    onCheckedChange = { 
                        try {
                            offScreenPowersave = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_OFF_SCREEN_POWERSAVE, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("off_screen_powersave", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Off Screen Powersave", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // CPUSet Tweaks Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "CPUSet Tweaks",
                    subtitle = "Tweaks CPU Set",
                    checked = cpusetTweaks,
                    onCheckedChange = { 
                        try {
                            cpusetTweaks = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_CPUSET_TWEAKS, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("cpuset_tweaks", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling CPUSet Tweaks", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Init-Boot Performance Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Init-Boot Performance",
                    subtitle = "Temporary performance boost during boot",
                    checked = initBootPerformance,
                    onCheckedChange = { 
                        try {
                            initBootPerformance = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_INIT_BOOT_PERFORMANCE, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("init_boot_performance", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Init-Boot Performance", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ZRAM Tweaks Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "ZRAM Tweaks",
                    subtitle = "Enforce page-cluster 0 & VMA readahead tweaks",
                    checked = zramTweaks,
                    onCheckedChange = { 
                        try {
                            zramTweaks = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZRAM_TWEAKS, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zram_tweaks", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling ZRAM Tweaks", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // Swappiness Tuner Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingToggleItem(
                        title = "Swappiness Tuner",
                        subtitle = if (swappinessTunerEnabled) "Adjust swappiness value (Current: ${swappinessTunerVal.toInt()})" else "Adjust swappiness value",
                        checked = swappinessTunerEnabled,
                        onCheckedChange = { 
                            try {
                                swappinessTunerEnabled = it
                                showRebootToast()
                                if (!it) {
                                    swappinessTunerVal = 30f
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SWAPPINESS_TUNER, 30L)
                                    ZoyaKernelIoctl.writeFeature("swappiness_tuner", "0")
                                    ZoyaKernelIoctl.writeFeature("swappiness", "30")
                                } else {
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SWAPPINESS_TUNER, swappinessTunerVal.toLong())
                                    ZoyaKernelIoctl.writeFeature("swappiness_tuner", "1")
                                }
                            } catch (e: Throwable) {
                                android.util.Log.e("ZoyaKernelSettings", "Error toggling Swappiness Tuner", e)
                            }
                        }
                    )
                    
                    AnimatedVisibility(visible = swappinessTunerEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = swappinessTunerVal,
                                onValueChange = { 
                                    try {
                                        swappinessTunerVal = it 
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SWAPPINESS_TUNER, it.toLong())
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error updating swappiness slider", e)
                                    }
                                },
                                onValueChangeFinished = {
                                    try {
                                        ZoyaKernelIoctl.writeFeature("swappiness", swappinessTunerVal.toInt().toString())
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error saving swappiness", e)
                                    }
                                },
                                valueRange = 10f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = PrimaryAccent,
                                    inactiveTrackColor = Color.DarkGray
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Governor Enforcer Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingToggleItem(
                        title = "Governor Enforcer",
                        subtitle = if (govEnforcerEnabled) "Enforce CPU governor ($enforcedGovernor)" else "Enforce user predefined CPU governor",
                        checked = govEnforcerEnabled,
                        onCheckedChange = { 
                            try {
                                govEnforcerEnabled = it
                                ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_GOV_ENFORCER, if (it) 1L else 0L)
                                ZoyaKernelIoctl.writeFeature("gov_enforcer", if (it) "1" else "0")
                                if (it && enforcedGovernor.isNotBlank()) {
                                    ZoyaKernelIoctl.applyGovernor(enforcedGovernor)
                                }
                                showRebootToast()
                            } catch (e: Throwable) {
                                android.util.Log.e("ZoyaKernelSettings", "Error toggling Governor Enforcer", e)
                            }
                        }
                    )

                    AnimatedVisibility(visible = govEnforcerEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = Color.White, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "Select Target Governor",
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = Color(0xFF9E9E9E)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            var governorDropdownExpanded by remember { mutableStateOf(false) }
                            var dropdownWidthPx by remember { mutableIntStateOf(0) }
                            val density = LocalDensity.current

                            Box(modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { governorDropdownExpanded = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .onGloballyPositioned { dropdownWidthPx = it.size.width },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ContainerDark
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = enforcedGovernor.ifBlank { "Select Governor" },
                                            fontFamily = GoogleSansFlex,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 16.sp,
                                            color = Color.White
                                        )
                                        Icon(
                                            imageVector = if (governorDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (governorDropdownExpanded) "Collapse governors" else "Expand governors",
                                            tint = PrimaryAccent
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = governorDropdownExpanded,
                                    onDismissRequest = { governorDropdownExpanded = false },
                                    modifier = Modifier
                                        .then(
                                            if (dropdownWidthPx > 0) {
                                                Modifier.width(with(density) { dropdownWidthPx.toDp() })
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .background(SurfaceElevated)
                                ) {
                                    if (availableGovernors.isEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "No governors available",
                                                    fontFamily = GoogleSansFlex,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 15.sp,
                                                    color = TextSecondary
                                                )
                                            },
                                            onClick = { governorDropdownExpanded = false },
                                            enabled = false
                                        )
                                    } else {
                                        availableGovernors.forEach { gov ->
                                            val isSelected = enforcedGovernor.equals(gov, ignoreCase = true)
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = gov,
                                                        fontFamily = GoogleSansFlex,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        fontSize = 15.sp,
                                                        color = if (isSelected) PrimaryAccent else TextPrimary
                                                    )
                                                },
                                                trailingIcon = if (isSelected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Selected",
                                                            tint = PrimaryAccent
                                                        )
                                                    }
                                                } else null,
                                                onClick = {
                                                    governorDropdownExpanded = false
                                                    try {
                                                        enforcedGovernor = gov
                                                        ZoyaKernelIoctl.writeFeature("governor", gov)
                                                        ZoyaKernelIoctl.applyGovernor(gov)
                                                        showRebootToast()
                                                    } catch (e: Throwable) {
                                                        android.util.Log.e("ZoyaKernelSettings", "Error setting governor $gov", e)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            var showResetDialog by remember { mutableStateOf(false) }

            Button(
                onClick = { showResetDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentRed
                )
            ) {
                Text(
                    text = "Reset To Default",
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = Color.White
                )
            }

            if (showResetDialog) {
                ZoyaConfirmDialog(
                    title = "Reset To Default",
                    message = "Reset all Zoya Kernel settings to their default values?",
                    confirmText = "Reset",
                    onDismiss = { showResetDialog = false },
                    onConfirm = {
                        showResetDialog = false
                        try {
                            val defaultConfig = ZoyaKernelConfig()
                            zoyaThermal = defaultConfig.zoyaThermal
                            kanaBoost = defaultConfig.kanaBoost
                            performanceMode = defaultConfig.performanceMode
                            qosAudioTweaks = defaultConfig.qosAudioTweaks
                            offScreenPowersave = defaultConfig.offScreenPowersave
                            cpusetTweaks = defaultConfig.cpusetTweaks
                            initBootPerformance = defaultConfig.initBootPerformance
                            zramTweaks = defaultConfig.zramTweaks
                            swappinessTunerEnabled = defaultConfig.swappinessTunerEnabled
                            swappinessTunerVal = defaultConfig.swappinessTunerVal
                            govEnforcerEnabled = defaultConfig.govEnforcerEnabled
                            enforcedGovernor = defaultConfig.enforcedGovernor

                            ZoyaKernelIoctl.resetStorage()
                            ZoyaKernelIoctl.applyAllSettings(context)
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error resetting settings to default", e)
                        }
                    }
                )
            }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
fun SettingToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 18.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = Color.White
            )
        }
        
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrimaryAccent,
                uncheckedThumbColor = Color.LightGray,
                uncheckedTrackColor = Color.DarkGray
            )
        )
    }
}
