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

import android.app.Dialog
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.mutableStateOf
import java.util.concurrent.Executors

class ZoyaStopChargingTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeDialog: Dialog? = null

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTileState()
    }

    override fun onDestroy() {
        dismissActiveDialog()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        tileExecutor.execute {
            val supported = ZoyaKernelIoctl.isChargeStopSupported()
            mainHandler.post {
                if (!supported) {
                    updateUnsupportedTileUi()
                    return@post
                }
                if (isLocked) {
                    unlockAndRun { showChargeStopDialog() }
                } else {
                    showChargeStopDialog()
                }
            }
        }
    }

    private fun dismissActiveDialog() {
        try {
            activeDialog?.dismiss()
        } catch (_: Throwable) {
        }
        activeDialog = null
    }

    private fun showChargeStopDialog() {
        dismissActiveDialog()

        var manualEnabled = ZoyaKernelIoctl.cachedConfig.chargeStopEnabled
        var autoEnabled = ZoyaKernelIoctl.cachedConfig.chargeAutoStopEnabled
        var threshold = ZoyaKernelIoctl.cachedConfig.chargeStopThreshold.coerceIn(80, 95)

        val themedContext = ContextThemeWrapper(this, R.style.Theme_ZoyaKernelManager_QsDialog)
        val dialog = Dialog(themedContext, R.style.Theme_ZoyaKernelManager_QsDialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCanceledOnTouchOutside(true)

        val density = resources.displayMetrics.density
        fun dp(v: Float): Int = (v * density + 0.5f).toInt()

        val fontMedium = try {
            resources.getFont(R.font.googlesansflex_24pt_medium)
        } catch (_: Throwable) {
            Typeface.DEFAULT_BOLD
        }
        val fontRegular = try {
            resources.getFont(R.font.googlesansflex_24pt_regular)
        } catch (_: Throwable) {
            Typeface.DEFAULT
        }

        val bgDark = Color.parseColor("#161311")
        val cardDark = Color.parseColor("#241F1B")
        val surfaceElevated = Color.parseColor("#362E27")
        val textPrimary = Color.parseColor("#F3EFEA")
        val textSecondary = Color.parseColor("#B5ABA0")
        val accentManual = Color.parseColor("#D96B52")
        val accentAuto = Color.parseColor("#9FB878")
        val accentOff = Color.parseColor("#B5ABA0")

        val root = LinearLayout(themedContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(14f), dp(16f), dp(16f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22f).toFloat()
                setColor(bgDark)
                setStroke(dp(1f), Color.argb(36, 255, 255, 255))
            }
        }

        // Compact header row
        val header = LinearLayout(themedContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12f)
            }
        }

        val titleView = TextView(themedContext).apply {
            text = "Stop Charging"
            typeface = fontMedium
            setTextColor(textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val statusBadge = TextView(themedContext).apply {
            typeface = fontMedium
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(10f), dp(3f), dp(10f), dp(3f))
        }

        header.addView(titleView)
        header.addView(statusBadge)
        root.addView(header)

        data class ToggleTileRefs(
            val container: LinearLayout,
            val check: TextView,
            val tag: TextView,
            val accent: Int
        )

        fun buildToggleTile(
            title: String,
            initialTag: String,
            accentColor: Int,
            onTap: () -> Unit
        ): ToggleTileRefs {
            val tile = LinearLayout(themedContext).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12f), dp(11f), dp(12f), dp(11f))
                isClickable = true
                isFocusable = true
            }

            val topRow = LinearLayout(themedContext).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8f)
                }
            }

            val dot = View(themedContext).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentColor)
                }
                layoutParams = LinearLayout.LayoutParams(dp(8f), dp(8f))
            }

            val spacer = View(themedContext).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            }

            val check = TextView(themedContext).apply {
                text = "✓"
                typeface = fontMedium
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }

            topRow.addView(dot)
            topRow.addView(spacer)
            topRow.addView(check)

            val nameView = TextView(themedContext).apply {
                text = title
                typeface = fontMedium
                setTextColor(textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                maxLines = 1
            }

            val tagView = TextView(themedContext).apply {
                text = initialTag
                typeface = fontRegular
                setTextColor(textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(1f)
                }
            }

            tile.addView(topRow)
            tile.addView(nameView)
            tile.addView(tagView)
            tile.setOnClickListener { onTap() }

            return ToggleTileRefs(tile, check, tagView, accentColor)
        }

        lateinit var manualTile: ToggleTileRefs
        lateinit var autoTile: ToggleTileRefs

        fun styleTile(refs: ToggleTileRefs, active: Boolean) {
            val baseDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14f).toFloat()
                setColor(if (active) surfaceElevated else cardDark)
                if (active) {
                    setStroke(dp(1.5f), refs.accent)
                } else {
                    setStroke(dp(1f), Color.argb(18, 255, 255, 255))
                }
            }
            val rippleColor = ColorStateList.valueOf(
                Color.argb(56, Color.red(refs.accent), Color.green(refs.accent), Color.blue(refs.accent))
            )
            refs.container.background = RippleDrawable(rippleColor, baseDrawable, null)
            refs.check.visibility = if (active) View.VISIBLE else View.INVISIBLE
        }

        fun updateDialogUi() {
            val badgeText: String
            val badgeColor: Int
            when {
                manualEnabled -> {
                    badgeText = "Stopped"
                    badgeColor = accentManual
                }
                autoEnabled -> {
                    badgeText = "Auto $threshold%"
                    badgeColor = accentAuto
                }
                else -> {
                    badgeText = "Off"
                    badgeColor = accentOff
                }
            }

            statusBadge.text = badgeText
            statusBadge.setTextColor(badgeColor)
            statusBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(50f).toFloat()
                setColor(Color.argb(44, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)))
            }

            manualTile.tag.text = if (manualEnabled) "Active" else "Stop now"
            autoTile.tag.text = "At $threshold%"
            styleTile(manualTile, manualEnabled)
            styleTile(autoTile, autoEnabled)
        }

        manualTile = buildToggleTile("Stop Charging", "Stop now", accentManual) {
            manualEnabled = !manualEnabled
            updateDialogUi()
            updateTileUi(manualEnabled, autoEnabled, threshold)
            liveChargeStopEnabled.value = manualEnabled
            val next = manualEnabled
            tileExecutor.execute {
                try {
                    ZoyaKernelIoctl.sendIoctl(
                        ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP,
                        if (next) 1L else 0L
                    )
                    ZoyaKernelIoctl.writeFeature("charge_stop", if (next) "1" else "0")
                } catch (e: Throwable) {
                    android.util.Log.e("ZoyaStopChargingQS", "Error toggling Stop Charging", e)
                }
            }
        }

        autoTile = buildToggleTile("Auto Stop", "At $threshold%", accentAuto) {
            autoEnabled = !autoEnabled
            updateDialogUi()
            updateTileUi(manualEnabled, autoEnabled, threshold)
            liveAutoStopEnabled.value = autoEnabled
            val next = autoEnabled
            val pct = threshold
            tileExecutor.execute {
                try {
                    if (next) {
                        ZoyaKernelIoctl.sendIoctl(
                            ZoyaKernelIoctl.CMD_ZOYA_CHARGE_STOP_THRESHOLD,
                            pct.toLong()
                        )
                    }
                    ZoyaKernelIoctl.sendIoctl(
                        ZoyaKernelIoctl.CMD_ZOYA_CHARGE_AUTO_STOP,
                        if (next) 1L else 0L
                    )
                    ZoyaKernelIoctl.writeFeature("charge_auto_stop", if (next) "1" else "0")
                } catch (e: Throwable) {
                    android.util.Log.e("ZoyaStopChargingQS", "Error toggling Auto Stop Charging", e)
                }
            }
        }

        val row = LinearLayout(themedContext).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        manualTile.container.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { marginEnd = dp(4f) }

        autoTile.container.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { marginStart = dp(4f) }

        row.addView(manualTile.container)
        row.addView(autoTile.container)
        root.addView(row)

        updateDialogUi()

        val maxWidthPx = dp(316f)
        val screenWidthPx = resources.displayMetrics.widthPixels
        val dialogWidth = minOf(screenWidthPx - dp(40f), maxWidthPx)
        root.minimumWidth = dialogWidth

        dialog.setContentView(
            root,
            ViewGroup.LayoutParams(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.CENTER)
        }
        dialog.setOnShowListener {
            dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
            root.alpha = 0f
            root.scaleX = 0.94f
            root.scaleY = 0.94f
            root.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(150L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
        dialog.setOnDismissListener {
            if (activeDialog === dialog) {
                activeDialog = null
            }
        }

        activeDialog = dialog
        showDialog(dialog)

        if (!ZoyaKernelIoctl.isLoaded) {
            tileExecutor.execute {
                val config = try {
                    ZoyaKernelIoctl.readStorage()
                } catch (_: Throwable) {
                    ZoyaKernelIoctl.cachedConfig
                }
                mainHandler.post {
                    manualEnabled = config.chargeStopEnabled
                    autoEnabled = config.chargeAutoStopEnabled
                    threshold = config.chargeStopThreshold.coerceIn(80, 95)
                    if (activeDialog === dialog && dialog.isShowing) {
                        updateDialogUi()
                    }
                    updateTileUi(manualEnabled, autoEnabled, threshold)
                }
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

    private fun updateTileUi(manual: Boolean, auto: Boolean, threshold: Int) {
        val tile = qsTile ?: return
        tile.label = "Stop Charging"
        tile.subtitle = when {
            manual -> "Stopped"
            auto -> "Auto $threshold%"
            else -> "Off"
        }
        tile.state = if (manual || auto) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    private fun refreshTileState() {
        tileExecutor.execute {
            val supported = ZoyaKernelIoctl.isChargeStopSupported()
            if (!supported) {
                mainHandler.post { updateUnsupportedTileUi() }
                return@execute
            }
            val config = try {
                ZoyaKernelIoctl.readStorage()
            } catch (_: Throwable) {
                ZoyaKernelIoctl.cachedConfig
            }
            mainHandler.post {
                updateTileUi(
                    config.chargeStopEnabled,
                    config.chargeAutoStopEnabled,
                    config.chargeStopThreshold.coerceIn(80, 95)
                )
            }
        }
    }

    companion object {
        private val tileExecutor = Executors.newSingleThreadExecutor()
        val liveChargeStopEnabled = mutableStateOf<Boolean?>(null)
        val liveAutoStopEnabled = mutableStateOf<Boolean?>(null)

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
