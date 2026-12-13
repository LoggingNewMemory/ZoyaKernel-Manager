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
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PerformanceProfile(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val performance: Float,
    val battery: Float,
    val heat: Float
) {
    CUSTOM(
        id = "custom",
        title = "Custom",
        subtitle = "Customize individual drivers in ZoyaKernel Settings",
        accent = AccentSand,
        performance = 0.65f,
        battery = 0.65f,
        heat = 0.50f
    ),
    POWER_SAVE(
        id = "powersave",
        title = "Power Save",
        subtitle = "Prioritizes battery life and lower thermals",
        accent = AccentOlive,
        performance = 0.35f,
        battery = 0.95f,
        heat = 0.22f
    ),
    BALANCED(
        id = "balanced",
        title = "Balanced",
        subtitle = "Default mix of smoothness, efficiency, and thermals",
        accent = PrimaryAccent,
        performance = 0.68f,
        battery = 0.72f,
        heat = 0.46f
    ),
    PERFORMANCE(
        id = "performance",
        title = "Performance",
        subtitle = "Maximum responsiveness and sustained clock speeds",
        accent = Color(0xFFE05A67),
        performance = 0.96f,
        battery = 0.28f,
        heat = 0.88f
    );

    companion object {
        fun fromId(id: String?): PerformanceProfile {
            return entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CUSTOM
        }
    }
}

internal fun buildPresetConfig(profile: PerformanceProfile): ZoyaKernelConfig {
    val current = ZoyaKernelIoctl.cachedConfig
    return when (profile) {
        PerformanceProfile.POWER_SAVE -> current.copy(
            zoyaThermal = false,
            kanaBoost = false,
            qosAudioTweaks = false,
            offScreenPowersave = true,
            cpusetTweaks = true,
            initBootPerformance = false,
            zramTweaks = true,
            swappinessTunerEnabled = true,
            swappinessTunerVal = 60f,
            govEnforcerEnabled = true,
            enforcedGovernor = "schedutil",
            perfProfile = profile.id
        )
        PerformanceProfile.BALANCED -> current.copy(
            zoyaThermal = true,
            kanaBoost = false,
            qosAudioTweaks = true,
            offScreenPowersave = true,
            cpusetTweaks = true,
            initBootPerformance = true,
            zramTweaks = true,
            swappinessTunerEnabled = true,
            swappinessTunerVal = 30f,
            govEnforcerEnabled = true,
            enforcedGovernor = "schedutil",
            perfProfile = profile.id
        )
        PerformanceProfile.PERFORMANCE -> current.copy(
            zoyaThermal = true,
            kanaBoost = true,
            qosAudioTweaks = true,
            offScreenPowersave = false,
            cpusetTweaks = true,
            initBootPerformance = true,
            zramTweaks = true,
            swappinessTunerEnabled = true,
            swappinessTunerVal = 15f,
            govEnforcerEnabled = true,
            enforcedGovernor = "schedutil",
            perfProfile = profile.id
        )
        PerformanceProfile.CUSTOM -> current.copy(perfProfile = profile.id)
    }
}

internal fun applyPerformanceProfile(
    context: Context,
    profile: PerformanceProfile
): ZoyaKernelConfig {
    val newConfig = if (profile == PerformanceProfile.CUSTOM) {
        val customConfig = ZoyaKernelIoctl.cachedConfig.copy(perfProfile = profile.id)
        ZoyaKernelIoctl.writeFeature("perf_profile", profile.id)
        ZoyaKernelIoctl.sendIoctl(ZoyaKernelIoctl.CMD_ZOYA_PERF_PROFILE, 0L)
        customConfig
    } else {
        val presetConfig = buildPresetConfig(profile)
        ZoyaKernelIoctl.syncStorage(presetConfig)
        ZoyaKernelIoctl.applyAllSettings(context)
        presetConfig
    }
    ZoyaPerformanceTileService.requestTileUpdate(context)
    return newConfig
}

@Composable
fun ZoyaKernelPerformanceScreen(onNavigateBack: () -> Unit = {}) {
    BackHandler(onBack = onNavigateBack)
    val context = LocalContext.current

    var currentConfig by remember { mutableStateOf(ZoyaKernelIoctl.cachedConfig) }
    var selectedProfile by remember {
        mutableStateOf(PerformanceProfile.fromId(ZoyaKernelIoctl.cachedConfig.perfProfile))
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val config = ZoyaKernelIoctl.readStorage()
            withContext(Dispatchers.Main) {
                currentConfig = config
                selectedProfile = PerformanceProfile.fromId(config.perfProfile)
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
                text = "ZoyaKernel Performance",
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(0xFFE05A67))) { append("Performance ") }
                    withStyle(SpanStyle(color = AccentSand)) { append("settings ") }
                    withStyle(SpanStyle(color = Color.White)) { append("for embedded ") }
                    withStyle(SpanStyle(color = AccentOlive)) { append("kernel system") }
                },
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Light,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Triangle Visualization Card (hidden for Custom)
        AnimatedVisibility(visible = selectedProfile != PerformanceProfile.CUSTOM) {
            Column {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardDark)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PerformanceTriangleChart(
                            performance = selectedProfile.performance,
                            battery = selectedProfile.battery,
                            heat = selectedProfile.heat,
                            accentColor = selectedProfile.accent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // Preset Selector
        PerformanceProfile.entries.forEach { profile ->
            val isSelected = selectedProfile == profile
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) profile.accent else Color.Transparent,
                animationSpec = tween(250),
                label = "PresetBorder"
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clickable {
                        if (selectedProfile == profile) return@clickable
                        selectedProfile = profile
                        currentConfig = applyPerformanceProfile(context, profile)
                    },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) SurfaceElevated else CardDark
                ),
                border = if (isSelected) BorderStroke(1.5.dp, borderColor) else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.title,
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = profile.subtitle,
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }

                    if (isSelected) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(profile.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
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
                            ComponentName(context, ZoyaPerformanceTileService::class.java),
                            "Zoya Perf",
                            Icon.createWithResource(context, R.drawable.ic_qs_performance),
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
                        android.util.Log.e("ZoyaPerf", "Failed to request QS tile", e)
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

        // Note Card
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
                    contentDescription = "Note",
                    tint = AccentSand,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "This only provides in-kernel performance tweaks, you are FREE to use other performance modules if you wish to",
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

@Composable
private fun PerformanceTriangleChart(
    performance: Float,
    battery: Float,
    heat: Float,
    accentColor: Color
) {
    val animPerf by animateFloatAsState(
        targetValue = performance.coerceIn(0.1f, 1.0f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "PerfAnim"
    )
    val animBat by animateFloatAsState(
        targetValue = battery.coerceIn(0.1f, 1.0f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "BatAnim"
    )
    val animHeat by animateFloatAsState(
        targetValue = heat.coerceIn(0.1f, 1.0f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "HeatAnim"
    )
    val animAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 350),
        label = "AccentAnim"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Performance",
            fontFamily = GoogleSansFlex,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = Color(0xFFE05A67),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .size(190.dp)
        ) {
            val cx = size.width / 2f
            val cy = size.height * 0.56f
            val radius = size.minDimension * 0.44f

            // Angles: Top (-90°), Bottom-Left (150°), Bottom-Right (30°)
            val angles = listOf(
                -PI / 2.0,
                5.0 * PI / 6.0,
                PI / 6.0
            )

            fun pointAt(angleRad: Double, factor: Float): Offset {
                val r = radius * factor
                return Offset(
                    x = cx + (r * cos(angleRad)).toFloat(),
                    y = cy + (r * sin(angleRad)).toFloat()
                )
            }

            // Concentric guide triangles
            val gridColor = Color.White.copy(alpha = 0.14f)
            listOf(0.33f, 0.66f, 1.0f).forEach { scale ->
                val p0 = pointAt(angles[0], scale)
                val p1 = pointAt(angles[1], scale)
                val p2 = pointAt(angles[2], scale)
                val guidePath = Path().apply {
                    moveTo(p0.x, p0.y)
                    lineTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    close()
                }
                drawPath(
                    path = guidePath,
                    color = gridColor,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Center-to-vertex axis lines
            val center = Offset(cx, cy)
            angles.forEach { ang ->
                drawLine(
                    color = gridColor,
                    start = center,
                    end = pointAt(ang, 1.0f),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Value polygon
            val vPerf = pointAt(angles[0], animPerf)
            val vBat = pointAt(angles[1], animBat)
            val vHeat = pointAt(angles[2], animHeat)

            val dataPath = Path().apply {
                moveTo(vPerf.x, vPerf.y)
                lineTo(vBat.x, vBat.y)
                lineTo(vHeat.x, vHeat.y)
                close()
            }

            drawPath(
                path = dataPath,
                color = animAccent.copy(alpha = 0.30f)
            )
            drawPath(
                path = dataPath,
                color = animAccent,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Plotted vertex dots
            listOf(vPerf, vBat, vHeat).forEach { pt ->
                drawCircle(
                    color = animAccent,
                    radius = 5.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.2.dp.toPx(),
                    center = pt
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Battery",
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = AccentOlive
            )
            Text(
                text = "Heat",
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color(0xFFF2C94C)
            )
        }
    }
}
