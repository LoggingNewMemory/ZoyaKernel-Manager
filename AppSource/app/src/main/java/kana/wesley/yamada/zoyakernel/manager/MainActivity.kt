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

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import kana.wesley.yamada.zoyakernel.manager.ui.theme.ZoyaKernelManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Clean exit when pressing back from the dashboard
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishAffinity()
            }
        })

        // Warm up KanaSU root session & config cache in background
        Thread {
            ZoyaKernelIoctl.isNativeRootSupported()
            ZoyaKernelIoctl.readStorage()

            try {
                val rootWallpaper = java.io.File(cacheDir, "root_wallpaper")
                if (rootWallpaper.exists() && !rootWallpaper.canWrite()) {
                    val myUid = android.os.Process.myUid()
                    ZoyaKernelIoctl.runCommand("chown $myUid:$myUid ${rootWallpaper.absolutePath} || rm -f ${rootWallpaper.absolutePath}")
                }
            } catch (e: Throwable) {
                // Ignore
            }
        }.start()

        setContent {
            ZoyaKernelManagerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var currentScreen by remember { mutableStateOf("Dashboard") }
                    
                    AnimatedContent(
                        targetState = currentScreen,
                        label = "ScreenTransition",
                        transitionSpec = {
                            if ((targetState == "Settings" || targetState == "Performance" || targetState == "RecommendedModules" || targetState == "StopCharging" || targetState == "Terminal" || targetState == "BootImageEditor") && initialState == "Dashboard") {
                                (slideInHorizontally(
                                    animationSpec = tween(300),
                                    initialOffsetX = { fullWidth -> fullWidth }
                                ) + fadeIn(animationSpec = tween(300))).togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(300),
                                        targetOffsetX = { fullWidth -> -fullWidth / 2 }
                                    ) + fadeOut(animationSpec = tween(300))
                                )
                            } else {
                                (slideInHorizontally(
                                    animationSpec = tween(300),
                                    initialOffsetX = { fullWidth -> -fullWidth / 2 }
                                ) + fadeIn(animationSpec = tween(300))).togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(300),
                                        targetOffsetX = { fullWidth -> fullWidth }
                                    ) + fadeOut(animationSpec = tween(300))
                                )
                            }
                        }
                    ) { targetScreen ->
                        when (targetScreen) {
                            "Dashboard" -> DashboardScreen(
                                onNavigateToSettings = { currentScreen = "Settings" },
                                onNavigateToPerformance = { currentScreen = "Performance" },
                                onNavigateToRecommendedModules = { currentScreen = "RecommendedModules" },
                                onNavigateToStopCharging = { currentScreen = "StopCharging" },
                                onNavigateToTerminal = { currentScreen = "Terminal" },
                                onNavigateToBootImageEditor = { currentScreen = "BootImageEditor" }
                            )
                            "Settings" -> ZoyaKernelSettingsScreen(
                                onNavigateBack = { currentScreen = "Dashboard" },
                                onNavigateToPerformance = { currentScreen = "Performance" }
                            )
                            "Performance" -> ZoyaKernelPerformanceScreen(onNavigateBack = { currentScreen = "Dashboard" })
                            "RecommendedModules" -> RecommendedModulesScreen(onNavigateBack = { currentScreen = "Dashboard" })
                            "StopCharging" -> ZoyaStopChargingScreen(onNavigateBack = { currentScreen = "Dashboard" })
                            "Terminal" -> ZoyaTerminalScreen(onNavigateBack = { currentScreen = "Dashboard" })
                            "BootImageEditor" -> BootImageEditorScreen(onNavigateBack = { currentScreen = "Dashboard" })
                        }
                    }
                }
            }
        }
    }
}
