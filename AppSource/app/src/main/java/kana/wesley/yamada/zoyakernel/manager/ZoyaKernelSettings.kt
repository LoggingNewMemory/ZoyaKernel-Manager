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
fun ZoyaKernelSettingsScreen(onNavigateBack: () -> Unit = {}) {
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
    
    var zoyaAudioQos by remember { mutableStateOf(initialConfig.zoyaAudioQos) }
    var zoyaSleep by remember { mutableStateOf(initialConfig.zoyaSleep) }
    var zoyaCpuset by remember { mutableStateOf(initialConfig.zoyaCpuset) }
    var zoyaBoot by remember { mutableStateOf(initialConfig.zoyaBoot) }
    var zoyaZram by remember { mutableStateOf(initialConfig.zoyaZram) }
    var zoyaSwappinessVal by remember { mutableStateOf(initialConfig.zoyaSwappinessVal) }
    var zoyaSwappinessEnabled by remember { mutableStateOf(initialConfig.zoyaSwappinessEnabled) }
    var govEnforcerEnabled by remember { mutableStateOf(initialConfig.govEnforcerEnabled) }
    var enforcedGovernor by remember { mutableStateOf(initialConfig.enforcedGovernor) }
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
                zoyaAudioQos = config.zoyaAudioQos
                zoyaSleep = config.zoyaSleep
                zoyaCpuset = config.zoyaCpuset
                zoyaBoot = config.zoyaBoot
                zoyaZram = config.zoyaZram
                zoyaSwappinessEnabled = config.zoyaSwappinessEnabled
                zoyaSwappinessVal = config.zoyaSwappinessVal
                govEnforcerEnabled = config.govEnforcerEnabled
                enforcedGovernor = config.enforcedGovernor.ifBlank { curGov ?: "schedutil" }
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
            
            // Zoya Audio QoS Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Zoya Audio QoS",
                    subtitle = "Boost Audio Priority + PM QoS tuning",
                    checked = zoyaAudioQos,
                    onCheckedChange = { 
                        try {
                            zoyaAudioQos = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_AUDIO_QOS, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zoya_audio_qos", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya Audio QoS", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Zoya Sleep Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Zoya Sleep",
                    subtitle = "Drops CPU freq to min on screen off",
                    checked = zoyaSleep,
                    onCheckedChange = { 
                        try {
                            zoyaSleep = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_SLEEP, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zoya_sleep", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya Sleep", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // Zoya CPUSet Cpuset Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Zoya CPUSet",
                    subtitle = "Tweaks CPU Set",
                    checked = zoyaCpuset,
                    onCheckedChange = { 
                        try {
                            zoyaCpuset = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_CPUSET, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zoya_cpuset", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya CPUSet", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Zoya Boot Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Zoya Boot",
                    subtitle = "Temporary performance boost during boot",
                    checked = zoyaBoot,
                    onCheckedChange = { 
                        try {
                            zoyaBoot = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_BOOT, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zoya_boot", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya Boot", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Zoya ZRAM Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Zoya ZRAM",
                    subtitle = "Enforce page-cluster 0 & VMA readahead tweaks",
                    checked = zoyaZram,
                    onCheckedChange = { 
                        try {
                            zoyaZram = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_ZRAM, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("zoya_zram", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya ZRAM", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // Zoya Swappiness Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingToggleItem(
                        title = "Zoya Swappiness Tuner",
                        subtitle = if (zoyaSwappinessEnabled) "Adjust swappiness value (Current: ${zoyaSwappinessVal.toInt()})" else "Adjust swappiness value",
                        checked = zoyaSwappinessEnabled,
                        onCheckedChange = { 
                            try {
                                zoyaSwappinessEnabled = it
                                showRebootToast()
                                if (!it) {
                                    zoyaSwappinessVal = 30f
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_SWAP, 30L)
                                    ZoyaKernelIoctl.writeFeature("zoya_swappiness", "0")
                                    ZoyaKernelIoctl.writeFeature("swappiness", "30")
                                } else {
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_SWAP, zoyaSwappinessVal.toLong())
                                    ZoyaKernelIoctl.writeFeature("zoya_swappiness", "1")
                                }
                            } catch (e: Throwable) {
                                android.util.Log.e("ZoyaKernelSettings", "Error toggling Zoya Swappiness", e)
                            }
                        }
                    )
                    
                    AnimatedVisibility(visible = zoyaSwappinessEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = zoyaSwappinessVal,
                                onValueChange = { 
                                    try {
                                        zoyaSwappinessVal = it 
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_SWAP, it.toLong())
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error updating swappiness slider", e)
                                    }
                                },
                                onValueChangeFinished = {
                                    try {
                                        ZoyaKernelIoctl.writeFeature("swappiness", zoyaSwappinessVal.toInt().toString())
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
