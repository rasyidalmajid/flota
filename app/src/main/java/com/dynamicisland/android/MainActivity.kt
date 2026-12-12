package com.dynamicisland.android

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var diagText: TextView
    private lateinit var offsetXLabel: TextView
    private lateinit var offsetYLabel: TextView
    private lateinit var offsetXSlider: SeekBar
    private lateinit var offsetYSlider: SeekBar

    private var applyingCalibration = false
    private var lastCutoutRects: List<CutoutRectPx> = emptyList()
    private var lastInsetTopPx: Int = 0
    private var lastSafeTopPx: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        diagText = findViewById(R.id.diagText)
        offsetXLabel = findViewById(R.id.offsetXLabel)
        offsetYLabel = findViewById(R.id.offsetYLabel)
        offsetXSlider = findViewById(R.id.offsetXSlider)
        offsetYSlider = findViewById(R.id.offsetYSlider)

        window.decorView.setOnApplyWindowInsetsListener { _, insets ->
            captureInsets(insets)
            refresh()
            insets
        }

        findViewById<Button>(R.id.startPillBtn).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                openOverlayPermission()
            } else {
                startForegroundService(Intent(this, PillService::class.java))
                toast("Pill dimulai. Tap pill untuk expand, tekan lama untuk stop.")
            }
        }
        findViewById<Button>(R.id.stopPillBtn).setOnClickListener {
            stopService(Intent(this, PillService::class.java))
        }
        findViewById<Button>(R.id.overlayPermBtn).setOnClickListener { openOverlayPermission() }
        findViewById<Button>(R.id.notifAccessBtn).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.batteryBtn).setOnClickListener { openBatterySettings() }
        findViewById<Button>(R.id.appInfoBtn).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName"))
            )
        }
        findViewById<Button>(R.id.autostartBtn).setOnClickListener { openAutostart() }
        findViewById<Button>(R.id.copyDiagBtn).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("diagnostik", buildDiagnostic()))
            toast("Diagnostik tersalin")
        }
        findViewById<Button>(R.id.shareDiagBtn).setOnClickListener {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Flota Fase 0 — diagnostik ${Build.MODEL}")
                putExtra(Intent.EXTRA_TEXT, buildDiagnostic())
            }
            startActivity(Intent.createChooser(send, "Bagikan diagnostik"))
        }

        offsetXSlider.setOnSeekBarChangeListener(calibrationListener)
        offsetYSlider.setOnSeekBarChangeListener(calibrationListener)
    }

    override fun onResume() {
        super.onResume()
        loadCalibrationIntoSliders()
        refresh()
    }

    private val calibrationListener = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
            if (applyingCalibration) return
            val dx = offsetXSlider.progress - 80
            val dy = offsetYSlider.progress
            Calibration.put(
                this@MainActivity,
                Calibration.Offset(dxDp = dx, dyDp = dy),
            )
            updateCalibrationLabels(dx, dy)
            sendBroadcast(
                Intent(PillService.ACTION_RECALIBRATE).setPackage(packageName)
            )
        }

        override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
    }

    private fun loadCalibrationIntoSliders() {
        val offset = Calibration.get(this)
        applyingCalibration = true
        offsetXSlider.progress = (offset.dxDp + 80).coerceIn(0, 160)
        offsetYSlider.progress = offset.dyDp.coerceIn(0, 120)
        applyingCalibration = false
        updateCalibrationLabels(offset.dxDp, offset.dyDp)
    }

    private fun updateCalibrationLabels(dxDp: Int, dyDp: Int) {
        offsetXLabel.text = "Geser X: $dxDp dp"
        offsetYLabel.text = "Geser Y: $dyDp dp"
    }

    /**
     * Terukur di Redmi (HyperOS): rect dari listener insets awal bisa kosong,
     * sedangkan Display.getCutout() / rootWindowInsets realtime benar.
     * Urutan sumber: insets listener -> Display.getCutout() (API 31+) -> rootWindowInsets.
     */
    @Suppress("DEPRECATION")
    private fun currentDisplayCutout(): android.view.DisplayCutout? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            windowManager.defaultDisplay?.cutout?.let { return it }
        }
        return window.decorView.rootWindowInsets?.displayCutout
    }

    private fun captureInsets(insets: WindowInsets) {
        @Suppress("DEPRECATION")
        lastInsetTopPx = insets.systemWindowInsets.top
        val cutout = insets.displayCutout
        if (cutout != null && cutout.boundingRects.isNotEmpty()) {
            lastSafeTopPx = cutout.safeInsetTop
            lastCutoutRects = cutout.boundingRects.map { rect ->
                CutoutRectPx(rect.left, rect.top, rect.right, rect.bottom)
            }
        } else {
            val fallback = currentDisplayCutout()
            if (fallback != null && fallback.boundingRects.isNotEmpty()) {
                lastSafeTopPx = fallback.safeInsetTop
                lastCutoutRects = fallback.boundingRects.map { rect ->
                    CutoutRectPx(rect.left, rect.top, rect.right, rect.bottom)
                }
            } else {
                lastSafeTopPx = 0
                lastCutoutRects = emptyList()
            }
        }
    }

    private fun screenWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            (getSystemService(WindowManager::class.java).currentWindowMetrics.bounds.width())
        } else {
            resources.displayMetrics.widthPixels
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        // Key Secure publik tidak punya konstanta; nilai secure-nya literal ini.
        val enabled = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        return enabled.split(":").any { ComponentName.unflattenFromString(it)?.packageName == packageName }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun refresh() {
        if (!::statusText.isInitialized) return
        // Baca ulang dari rootWindowInsets realtime — sumber yang terbukti benar di HyperOS.
        window.decorView.rootWindowInsets?.let { captureInsets(it) }
        val overlay = Settings.canDrawOverlays(this)
        val notifListener = isNotificationListenerEnabled()
        val battery = isIgnoringBatteryOptimizations()
        statusText.text = buildString {
            appendLine("Overlay di atas aplikasi : ${yesNo(overlay)}")
            appendLine("Notification Access      : ${yesNo(notifListener)}  (listener belum diimplementasikan di spike)")
            append("Battery opt. dikecualikan : ${yesNo(battery)}")
        }
        diagText.text = buildDiagnostic()
    }

    private fun yesNo(value: Boolean) = if (value) "YA" else "BELUM"

    private fun buildDiagnostic(): String {
        val metrics = resources.displayMetrics
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val widthPx = screenWidthPx()
        val mode = CutoutProfile.classify(widthPx, metrics.density, lastCutoutRects)
        val topmost = CutoutProfile.topmost(lastCutoutRects)

        return buildString {
            appendLine("=== DEVICE ===")
            appendLine("Brand      : ${Build.BRAND}")
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Model      : ${Build.MODEL}")
            appendLine("Device     : ${Build.DEVICE}")
            appendLine("Product    : ${Build.PRODUCT}")
            appendLine("Android    : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Build ID   : ${Build.ID}")
            appendLine("Fingerprint: ${Build.FINGERPRINT}")
            appendLine()
            appendLine("=== DISPLAY ===")
            appendLine("Ukuran px  : ${metrics.widthPixels} x ${metrics.heightPixels}")
            appendLine("Lebar ukur : $widthPx px")
            appendLine("Density    : ${metrics.density} (dpi=${metrics.densityDpi})")
            appendLine("Refresh    : ${windowManager.defaultDisplay.refreshRate} Hz")
            appendLine("Inset atas : $lastInsetTopPx px")
            appendLine("Safe top   : $lastSafeTopPx px (cutout)")
            appendLine("Jumlah cutout rect: ${lastCutoutRects.size}")
            lastCutoutRects.forEachIndexed { index, rect ->
                appendLine(
                    "  [$index] L=${rect.left} T=${rect.top} R=${rect.right} B=${rect.bottom} " +
                        "(${rect.widthPx}x${rect.heightPx}px, " +
                        "${rect.widthPx / metrics.density} x ${rect.heightPx / metrics.density} dp)"
                )
            }
            appendLine("Mode pill  : $mode")
            if (topmost != null) {
                appendLine("Center X   : ${topmost.centerXPx} px")
            }
            appendLine()
            appendLine("=== CUTOUT SUMBER ALTERNATIF ===")
            append(buildAlternativeCutoutDiagnostic(metrics.density))
            appendLine()
            appendLine("=== MEMORY ===")
            appendLine("Total RAM  : ${memory.totalMem / (1024 * 1024)} MB")
            appendLine("Avail RAM  : ${memory.availMem / (1024 * 1024)} MB")
            appendLine("Low RAM dev: ${activityManager.isLowRamDevice}")
            appendLine()
            appendLine("=== PERMISSION ===")
            appendLine("Overlay    : ${Settings.canDrawOverlays(this@MainActivity)}")
            appendLine("NotifAccess: ${isNotificationListenerEnabled()}")
            appendLine("BatteryExempt: ${isIgnoringBatteryOptimizations()}")
            appendLine()
            appendLine("=== CALIBRATION ===")
            val offset = Calibration.get(this@MainActivity)
            append("dx=${offset.dxDp}dp dy=${offset.dyDp}dp")
        }
    }

    /**
     * Fase 0 di Redmi/HyperOS: insets activity tidak mengembalikan boundingRects.
     * Fungsi ini mengumpulkan sumber pengukuran lain agar ronde berikutnya bisa
     * membandingkan: rootWindowInsets realtime, Display.getCutout(),
     * WindowMetrics insets, dan config cutout dari framework.
     */
    @Suppress("DEPRECATION")
    private fun buildAlternativeCutoutDiagnostic(density: Float): String {
        fun formatRects(rects: List<android.graphics.Rect>): String =
            if (rects.isEmpty()) "(kosong)" else rects.joinToString("; ") { rect ->
                "L=${rect.left} T=${rect.top} R=${rect.right} B=${rect.bottom} " +
                    "(${rect.width()}x${rect.height()}px, " +
                    "${rect.width() / density} x ${rect.height() / density} dp)"
            }

        return buildString {
            val rootCutout = window.decorView.rootWindowInsets?.displayCutout
            appendLine("rootWindowInsets      : ${rootCutout?.let { formatRects(it.boundingRects) } ?: "null"}")
            if (rootCutout != null) {
                appendLine(
                    "  safe L/T/R/B          : ${rootCutout.safeInsetLeft}/${rootCutout.safeInsetTop}/" +
                        "${rootCutout.safeInsetRight}/${rootCutout.safeInsetBottom} px"
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val displayCutout = windowManager.defaultDisplay?.cutout
                appendLine("Display.getCutout()   : ${displayCutout?.let { formatRects(it.boundingRects) } ?: "null"}")
            } else {
                appendLine("Display.getCutout()   : (butuh API 31+)")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val typeInsets = windowManager.currentWindowMetrics.windowInsets
                val cutoutInsets = typeInsets.getInsets(WindowInsets.Type.displayCutout())
                appendLine(
                    "WindowMetrics cutout  : L=${cutoutInsets.left} T=${cutoutInsets.top} " +
                        "R=${cutoutInsets.right} B=${cutoutInsets.bottom} px, " +
                        "visible=${typeInsets.isVisible(WindowInsets.Type.displayCutout())}"
                )
            }

            val statusBarHeightId = resources.getIdentifier("status_bar_height", "dimen", "android")
            val statusBarHeight = if (statusBarHeightId != 0) {
                resources.getDimensionPixelSize(statusBarHeightId)
            } else {
                -1
            }
            appendLine("status_bar_height     : $statusBarHeight px")

            val cutoutConfigId = resources.getIdentifier(
                "config_mainBuiltInDisplayCutout",
                "string",
                "android",
            )
            val cutoutConfig = if (cutoutConfigId != 0) {
                runCatching { resources.getString(cutoutConfigId) }.getOrNull()
            } else {
                null
            }
            appendLine("framework cutout path : ${cutoutConfig ?: "(tidak terbaca)"}")
        }
    }

    private fun openOverlayPermission() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            )
        )
    }

    private fun openBatterySettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName"))
            )
        }
    }

    private fun openAutostart() {
        val brand = Build.BRAND.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        if (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco") ||
            manufacturer.contains("xiaomi")
        ) {
            val intent = Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                )
            )
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                return
            }
        }
        // Transsion (Infinix/Itel): nama menu/komponen wajib dicatat dari HP asli di Fase 0.
        toast("Buka Info Aplikasi, lalu cari Autostart / Background activity. Catat label persisnya.")
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:$packageName"))
        )
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    @Suppress("unused")
    private fun unusedView(v: View) = v
}
