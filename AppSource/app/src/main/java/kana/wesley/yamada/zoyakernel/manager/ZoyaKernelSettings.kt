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
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    var anyaThermal by remember { mutableStateOf(initialConfig.anyaThermal) }
    var kanaBoost by remember { mutableStateOf(initialConfig.kanaBoost) }
    var performanceMode by remember { mutableStateOf(initialConfig.performanceMode) }
    
    var inahoAudio by remember { mutableStateOf(initialConfig.inahoAudio) }
    var tenebrion by remember { mutableStateOf(initialConfig.tenebrion) }
    var airaniCpuset by remember { mutableStateOf(initialConfig.airaniCpuset) }
    var sandevistan by remember { mutableStateOf(initialConfig.sandevistan) }
    var moonaZram by remember { mutableStateOf(initialConfig.moonaZram) }
    var sparxieSwap by remember { mutableStateOf(initialConfig.sparxieSwap) }
    var sparxieEnabled by remember { mutableStateOf(initialConfig.sparxieEnabled) }
    var govEnforcerEnabled by remember { mutableStateOf(initialConfig.govEnforcerEnabled) }
    var enforcedGovernor by remember { mutableStateOf(initialConfig.enforcedGovernor) }
    var availableGovernors by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val config = ZoyaKernelIoctl.readStorage()
            val govs = ZoyaKernelIoctl.getAvailableGovernors()
            val curGov = ZoyaKernelIoctl.getCurrentGovernor()
            withContext(Dispatchers.Main) {
                anyaThermal = config.anyaThermal
                kanaBoost = config.kanaBoost
                performanceMode = config.performanceMode
                inahoAudio = config.inahoAudio
                tenebrion = config.tenebrion
                airaniCpuset = config.airaniCpuset
                sandevistan = config.sandevistan
                moonaZram = config.moonaZram
                sparxieEnabled = config.sparxieEnabled
                sparxieSwap = config.sparxieSwap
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
                                withStyle(SpanStyle(color = Color(0xFF26C6DA))) { append("ZoyaKernel ") }
                                withStyle(SpanStyle(color = Color.White)) { append("Built-In ") }
                                withStyle(SpanStyle(color = Color(0xFFA1D477))) { append("Driver") }
                            },
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Light,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Anya Melfissa Thermal Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Anya Melfissa Thermal",
                    subtitle = "Spoof temperature to 30 ish",
                    checked = anyaThermal,
                    onCheckedChange = { 
                        try {
                            anyaThermal = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ANYA_THERMAL, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("anya_thermal", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Anya Thermal", e)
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
                                    containerColor = if (performanceMode == "Balanced") Color(0xFF00ACC1) else Color(0xFF1C2830)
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
                                    containerColor = if (performanceMode == "Gaming") Color(0xFFE05A67) else Color(0xFF1C2830)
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
            
            // Inaho Audio Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Ochinai Inaho",
                    subtitle = "Boost Audio Priority + PM QoS tuning",
                    checked = inahoAudio,
                    onCheckedChange = { 
                        try {
                            inahoAudio = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_INAHO_AUDIO, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("inaho", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Inaho Audio", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Tenebrion Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Tenebrion",
                    subtitle = "Drops CPU freq to min on screen off",
                    checked = tenebrion,
                    onCheckedChange = { 
                        try {
                            tenebrion = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_TENEBRION, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("tenebrion", if (it) "1" else "0")
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Tenebrion", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // Airani Cpuset Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Airani Iofifteen",
                    subtitle = "Tweaks CPU Set",
                    checked = airaniCpuset,
                    onCheckedChange = { 
                        try {
                            airaniCpuset = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_AIRANI_CPUSET, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("airani", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Airani", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Sandevistan Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Sandevistan Boot",
                    subtitle = "Temporary performance boost during boot",
                    checked = sandevistan,
                    onCheckedChange = { 
                        try {
                            sandevistan = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SANDEVISTAN, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("sandevistan", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Sandevistan", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Moona Hoshinova ZRAM Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                SettingToggleItem(
                    title = "Moona Hoshinova ZRAM",
                    subtitle = "Enforce page-cluster 0 & VMA readahead tweaks",
                    checked = moonaZram,
                    onCheckedChange = { 
                        try {
                            moonaZram = it
                            ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_MOONA_ZRAM, if (it) 1L else 0L)
                            ZoyaKernelIoctl.writeFeature("moona_zram", if (it) "1" else "0")
                            showRebootToast()
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaKernelSettings", "Error toggling Moona ZRAM", e)
                        }
                    },
                    modifier = Modifier.padding(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            
            // Sparxie Swappiness Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingToggleItem(
                        title = "Sparxie Swappiness Tuner",
                        subtitle = if (sparxieEnabled) "Adjust swappiness value (Current: ${sparxieSwap.toInt()})" else "Adjust swappiness value",
                        checked = sparxieEnabled,
                        onCheckedChange = { 
                            try {
                                sparxieEnabled = it
                                showRebootToast()
                                if (!it) {
                                    sparxieSwap = 30f
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SPARXIE_SWAP, 30L)
                                    ZoyaKernelIoctl.writeFeature("sparxie", "0")
                                    ZoyaKernelIoctl.writeFeature("swappiness", "30")
                                } else {
                                    ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SPARXIE_SWAP, sparxieSwap.toLong())
                                    ZoyaKernelIoctl.writeFeature("sparxie", "1")
                                }
                            } catch (e: Throwable) {
                                android.util.Log.e("ZoyaKernelSettings", "Error toggling Sparxie Swappiness", e)
                            }
                        }
                    )
                    
                    AnimatedVisibility(visible = sparxieEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = sparxieSwap,
                                onValueChange = { 
                                    try {
                                        sparxieSwap = it 
                                        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_SPARXIE_SWAP, it.toLong())
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error updating swappiness slider", e)
                                    }
                                },
                                onValueChangeFinished = {
                                    try {
                                        ZoyaKernelIoctl.writeFeature("swappiness", sparxieSwap.toInt().toString())
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaKernelSettings", "Error saving swappiness", e)
                                    }
                                },
                                valueRange = 10f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color(0xFF00ACC1),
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

                            availableGovernors.forEach { gov ->
                                val isSelected = enforcedGovernor.equals(gov, ignoreCase = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = { 
                                        try {
                                            enforcedGovernor = gov
                                            ZoyaKernelIoctl.writeFeature("governor", gov)
                                            ZoyaKernelIoctl.applyGovernor(gov)
                                            showRebootToast()
                                        } catch (e: Throwable) {
                                            android.util.Log.e("ZoyaKernelSettings", "Error setting governor $gov", e)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Color(0xFF00ACC1) else Color(0xFF1C2830)
                                    )
                                ) {
                                    Text(
                                        text = gov,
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
                checkedTrackColor = Color(0xFF00ACC1),
                uncheckedThumbColor = Color.LightGray,
                uncheckedTrackColor = Color.DarkGray
            )
        )
    }
}
