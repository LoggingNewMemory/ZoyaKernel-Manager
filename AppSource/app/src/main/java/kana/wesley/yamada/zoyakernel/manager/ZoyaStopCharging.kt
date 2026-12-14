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

import android.app.StatusBarManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.BatteryManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kana.wesley.yamada.zoyakernel.manager.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ZoyaStopChargingScreen(onNavigateBack: () -> Unit = {}) {
    BackHandler(onBack = onNavigateBack)
    val context = LocalContext.current

    val initialConfig = ZoyaKernelIoctl.cachedConfig
    var isSupported by remember { mutableStateOf<Boolean?>(null) }
    var chargeStopEnabled by remember { mutableStateOf(initialConfig.chargeStopEnabled) }
    var chargeAutoStopEnabled by remember { mutableStateOf(initialConfig.chargeAutoStopEnabled) }
    var chargeStopThreshold by remember { mutableIntStateOf(initialConfig.chargeStopThreshold.coerceIn(80, 95)) }

    var batteryLevel by remember { mutableIntStateOf(-1) }
    var batteryStatusText by remember { mutableStateOf("Unknown") }

    val qsChargeStopState by ZoyaStopChargingTileService.liveChargeStopEnabled
    LaunchedEffect(qsChargeStopState) {
        qsChargeStopState?.let { chargeStopEnabled = it }
    }

    val qsAutoStopState by ZoyaStopChargingTileService.liveAutoStopEnabled
    LaunchedEffect(qsAutoStopState) {
        qsAutoStopState?.let { chargeAutoStopEnabled = it }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val supported = ZoyaKernelIoctl.isChargeStopSupported()
            val config = ZoyaKernelIoctl.readStorage()
            withContext(Dispatchers.Main) {
                isSupported = supported
                chargeStopEnabled = if (supported) config.chargeStopEnabled else false
                chargeAutoStopEnabled = if (supported) config.chargeAutoStopEnabled else false
                chargeStopThreshold = config.chargeStopThreshold.coerceIn(80, 95)
            }
        }
    }

    DisposableEffect(context) {
        fun updateFromIntent(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) {
                batteryLevel = (level * 100) / scale
            }
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            batteryStatusText = when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                else -> "Unknown"
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                updateFromIntent(intent)
            }
        }

        val stickyIntent = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        updateFromIntent(stickyIntent)

        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {
            }
        }
    }

    val scrollState = rememberScrollState()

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
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Text(
                text = "Stop Charging",
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(0xFFE05A67))) { append("Manage ") }
                    withStyle(SpanStyle(color = PrimaryAccent)) { append("stop charging ") }
                    withStyle(SpanStyle(color = Color.White)) { append("method") }
                },
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Light,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Live Battery Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceElevated)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Battery Level",
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (batteryLevel >= 0) "$batteryLevel%" else "--%",
                        fontFamily = SFCompactRounded,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp,
                        color = TextPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .background(
                            color = when (batteryStatusText) {
                                "Charging" -> AccentOlive.copy(alpha = 0.2f)
                                "Not Charging", "Discharging" -> PrimaryAccent.copy(alpha = 0.2f)
                                else -> ContainerDark
                            },
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = batteryStatusText,
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = when (batteryStatusText) {
                            "Charging" -> AccentOlive
                            "Not Charging", "Discharging" -> PrimaryAccent
                            else -> TextSecondary
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isSupported == false) {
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
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Not Supported",
                        tint = AccentRed,
                        modifier = Modifier.size(36.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Not Supported on This Device",
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Your device's charger driver is not compatible with ZoyaKernel Stop Charging. Nothing is modified so fast charging and Turbo Charging remain untouched.",
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )
                }
            }
        } else if (isSupported == true) {
        // Enable / Stop Charging Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CardDark)
        ) {
            SettingToggleItem(
                title = "Enable Stop Charging",
                subtitle = if (chargeStopEnabled) "Charging is stopped via kernel IOCTL" else "Stop charging immediately",
                checked = chargeStopEnabled,
                onCheckedChange = { enabled ->
                    try {
                        chargeStopEnabled = enabled
                        ZoyaKernelIoctl.sendIoctl(
                            ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP,
                            if (enabled) 1L else 0L
                        )
                        ZoyaKernelIoctl.writeFeature("charge_stop", if (enabled) "1" else "0")
                        ZoyaStopChargingTileService.liveChargeStopEnabled.value = enabled
                        ZoyaStopChargingTileService.requestTileUpdate(context)
                    } catch (e: Throwable) {
                        android.util.Log.e("ZoyaStopCharging", "Error toggling Stop Charging", e)
                    }
                },
                modifier = Modifier.padding(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Auto Stop Charging Card (Battery Threshold 80% - 95%)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CardDark)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingToggleItem(
                    title = "Auto Stop Charging",
                    subtitle = if (chargeAutoStopEnabled) {
                        "Stop charging at $chargeStopThreshold%"
                    } else {
                        "Stop charging at battery threshold"
                    },
                    checked = chargeAutoStopEnabled,
                    onCheckedChange = { enabled ->
                        try {
                            chargeAutoStopEnabled = enabled
                            if (enabled) {
                                ZoyaKernelIoctl.sendIoctl(
                                    ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP_THRESHOLD,
                                    chargeStopThreshold.toLong()
                                )
                                ZoyaKernelIoctl.writeFeature(
                                    "charge_stop_threshold",
                                    chargeStopThreshold.toString()
                                )
                            }
                            ZoyaKernelIoctl.sendIoctl(
                                ZoyaKernelIoctl.CMD_ZOYA_CHARGE_AUTO_STOP,
                                if (enabled) 1L else 0L
                            )
                            ZoyaKernelIoctl.writeFeature("charge_auto_stop", if (enabled) "1" else "0")
                            ZoyaStopChargingTileService.liveAutoStopEnabled.value = enabled
                            ZoyaStopChargingTileService.requestTileUpdate(context)
                        } catch (e: Throwable) {
                            android.util.Log.e("ZoyaStopCharging", "Error toggling Auto Stop Charging", e)
                        }
                    }
                )

                AnimatedVisibility(visible = chargeAutoStopEnabled) {
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Battery Threshold",
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = TextSecondary
                            )
                            Text(
                                text = "$chargeStopThreshold%",
                                fontFamily = GoogleSansFlex,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = PrimaryAccent
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Slider(
                            value = chargeStopThreshold.toFloat(),
                            onValueChange = { value ->
                                val pct = value.roundToInt().coerceIn(80, 95)
                                if (pct != chargeStopThreshold) {
                                    chargeStopThreshold = pct
                                    try {
                                        ZoyaKernelIoctl.sendIoctl(
                                            ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP_THRESHOLD,
                                            pct.toLong()
                                        )
                                    } catch (e: Throwable) {
                                        android.util.Log.e("ZoyaStopCharging", "Error updating threshold", e)
                                    }
                                }
                            },
                            onValueChangeFinished = {
                                try {
                                    ZoyaKernelIoctl.sendIoctl(
                                        ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP_THRESHOLD,
                                        chargeStopThreshold.toLong()
                                    )
                                    ZoyaKernelIoctl.writeFeature(
                                        "charge_stop_threshold",
                                        chargeStopThreshold.toString()
                                    )
                                    ZoyaStopChargingTileService.requestTileUpdate(context)
                                } catch (e: Throwable) {
                                    android.util.Log.e("ZoyaStopCharging", "Error saving threshold", e)
                                }
                            },
                            valueRange = 80f..95f,
                            steps = 14,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = PrimaryAccent,
                                inactiveTrackColor = Color.DarkGray
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "80%",
                                fontFamily = GoogleSansFlex,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Text(
                                text = "95%",
                                fontFamily = GoogleSansFlex,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Button(
                onClick = {
                    try {
                        val sbm = context.getSystemService(StatusBarManager::class.java)
                        sbm?.requestAddTileService(
                            ComponentName(context, ZoyaStopChargingTileService::class.java),
                            "Stop Charging",
                            Icon.createWithResource(context, R.drawable.ic_qs_stop_charging),
                            context.mainExecutor
                        ) { resultCode ->
                            when (resultCode) {
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                                    Toast.makeText(context, "Added to Quick Settings", Toast.LENGTH_SHORT).show()
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                                    Toast.makeText(context, "Already in Quick Settings", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Throwable) {
                        android.util.Log.e("ZoyaStopCharging", "Failed to request QS tile", e)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent)
            ) {
                Text(
                    text = "Add to Quick Settings",
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Info Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ContainerDark)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Info",
                    tint = AccentSand,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "When Auto Stop Charging is active, charging stops once the battery reaches the selected threshold and resumes automatically after dropping 5% below it.",
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // USB Port Warning Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ContainerDark)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Warning",
                    tint = Color(0xFFF2C94C),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Warning: While Stop Charging is active, the USB port will be unusable (data transfer, ADB, and USB accessories will not work until charging is re-enabled). Do take a note, that this is a BETA feature.",
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
        }
        }
    }
}
