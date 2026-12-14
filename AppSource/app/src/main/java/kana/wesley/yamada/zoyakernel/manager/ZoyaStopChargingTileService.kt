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

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.compose.runtime.mutableStateOf
import java.util.concurrent.Executors

class ZoyaStopChargingTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { toggleChargeStop() }
        } else {
            toggleChargeStop()
        }
    }

    private fun toggleChargeStop() {
        tileExecutor.execute {
            if (!ZoyaKernelIoctl.isChargeStopSupported()) {
                mainHandler.post { updateUnsupportedTileUi() }
                return@execute
            }

            val currentConfig = try {
                ZoyaKernelIoctl.readStorage()
            } catch (_: Throwable) {
                ZoyaKernelIoctl.cachedConfig
            }
            val nextEnabled = !currentConfig.chargeStopEnabled

            try {
                ZoyaKernelIoctl.sendIoctl(
                    ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP,
                    if (nextEnabled) 1L else 0L
                )
                ZoyaKernelIoctl.writeFeature("charge_stop", if (nextEnabled) "1" else "0")
            } catch (e: Throwable) {
                android.util.Log.e("ZoyaStopChargingQS", "Error toggling Stop Charging", e)
            }

            mainHandler.post {
                liveChargeStopEnabled.value = nextEnabled
                updateTileUi(nextEnabled)
            }
        }
    }

    private fun updateUnsupportedTileUi() {
        val tile = qsTile ?: return
        tile.label = "Stop Charging"
        tile.subtitle = "Not supported"
        tile.state = Tile.STATE_UNAVAILABLE
        tile.updateTile()
    }

    private fun updateTileUi(stopped: Boolean) {
        val tile = qsTile ?: return
        tile.label = "Stop Charging"
        tile.subtitle = if (stopped) "Stopped" else "Off"
        tile.state = if (stopped) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    private fun refreshTileState() {
        tileExecutor.execute {
            if (!ZoyaKernelIoctl.isChargeStopSupported()) {
                mainHandler.post { updateUnsupportedTileUi() }
                return@execute
            }
            val config = try {
                ZoyaKernelIoctl.readStorage()
            } catch (_: Throwable) {
                ZoyaKernelIoctl.cachedConfig
            }
            mainHandler.post { updateTileUi(config.chargeStopEnabled) }
        }
    }

    companion object {
        private val tileExecutor = Executors.newSingleThreadExecutor()
        val liveChargeStopEnabled = mutableStateOf<Boolean?>(null)

        fun requestTileUpdate(context: Context) {
            try {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, ZoyaStopChargingTileService::class.java)
                )
            } catch (_: Throwable) {
                // Ignore if tile service is unavailable
            }
        }
    }
}
