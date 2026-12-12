package com.dynamicisland.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Spike Fase 0: pill overlay ringan berbasis View biasa (bukan Compose),
 * ukurannya dihitung dari DisplayCutout + kalibrasi manual.
 *
 * Tap = toggle expanded (spike). Tekan lama = stop service.
 */
class PillService : Service() {

    companion object {
        const val ACTION_RECALIBRATE = "com.dynamicisland.android.RECALIBRATE"
        private const val CHANNEL_ID = "pill_spike"
        private const val NOTIFICATION_ID = 1001
    }

    private lateinit var windowManager: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var leftText: TextView
    private lateinit var spacer: View
    private lateinit var rightText: TextView
    private lateinit var expandedText: TextView
    private lateinit var layoutParams: WindowManager.LayoutParams

    private var attached = false
    private var expanded = false
    private var batteryPercent: Int = -1
    private var lastCutoutRects: List<CutoutRectPx> = emptyList()
    private var lastInsetTopPx: Int = 0

    private val handler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            updateTexts()
            handler.postDelayed(this, 1_000L)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) {
                batteryPercent = (level * 100) / scale
                updateTexts()
            }
        }
    }

    private val recalibrateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateLayout()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        startForegroundWithNotification()
        buildPillView()

        val batteryIntent = registerReceiverCompat(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        batteryIntent?.let { batteryReceiver.onReceive(this, it) }
        registerReceiverCompat(recalibrateReceiver, IntentFilter(ACTION_RECALIBRATE))

        handler.post(tickRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!attached) {
            windowManager.addView(root, layoutParams)
            attached = true
            root.requestApplyInsets()
            updateLayout()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tickRunnable)
        unregisterReceiver(batteryReceiver)
        unregisterReceiver(recalibrateReceiver)
        if (attached) {
            runCatching { windowManager.removeView(root) }
            attached = false
        }
        super.onDestroy()
    }

    private fun registerReceiverCompat(receiver: BroadcastReceiver, filter: IntentFilter): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Pill berjalan", NotificationManager.IMPORTANCE_LOW)
        )
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Flota berjalan")
            .setContentText("Pill aktif — tap untuk membuka pengaturan")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()

        // Android 14 menuntut tipe FGS. Manifest mendeklarasikan specialUse|mediaPlayback.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildPillView() {
        val density = resources.displayMetrics.density
        fun dp(value: Float) = (value * density).toInt().coerceAtLeast(1)

        val pillBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(100f).toFloat()
            setColor(Color.BLACK)
        }

        leftText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            maxLines = 1
        }
        spacer = View(this)
        rightText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            maxLines = 1
        }
        val compactRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f), 0, dp(14f), 0)
            addView(leftText, LinearLayout.LayoutParams(0, dp(28f), 1f))
            addView(spacer, LinearLayout.LayoutParams(dp(10f), 1))
            addView(rightText, LinearLayout.LayoutParams(0, dp(28f), 1f))
        }

        expandedText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            visibility = View.GONE
            setPadding(dp(16f), dp(8f), dp(16f), dp(12f))
            text = "Spike expanded.\nTap lagi untuk mengecilkan.\nTekan lama pill untuk stop."
        }

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBackground
            addView(compactRow)
            addView(expandedText)
            setOnClickListener {
                expanded = !expanded
                expandedText.visibility = if (expanded) View.VISIBLE else View.GONE
                updateTexts()
                updateLayout()
            }
            setOnLongClickListener {
                stopSelf()
                true
            }
        }

        layoutParams = WindowManager.LayoutParams(
            dp(180f),
            dp(36f),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        @Suppress("DEPRECATION")
        root.setOnApplyWindowInsetsListener { _, insets: WindowInsets ->
            @Suppress("DEPRECATION")
            lastInsetTopPx = insets.systemWindowInsets.top
            val cutout = insets.displayCutout
            lastCutoutRects = cutout?.boundingRects?.map { rect ->
                CutoutRectPx(rect.left, rect.top, rect.right, rect.bottom)
            }.orEmpty()
            updateLayout()
            insets
        }
    }

    private fun screenWidthPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            resources.displayMetrics.widthPixels
        }
    }

    /**
     * Rect cutout terkini. Di HyperOS, insets listener overlay bisa kosong,
     * sedangkan Display.getCutout() (API 31+) mengembalikan rect yang benar
     * (terukur di Redmi: L512 T0 R568 B94). Fallback ke rect dari listener.
     */
    @Suppress("DEPRECATION")
    private fun currentCutoutRects(): List<CutoutRectPx> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cutout = windowManager.defaultDisplay?.cutout
            if (cutout != null && cutout.boundingRects.isNotEmpty()) {
                return cutout.boundingRects.map { rect ->
                    CutoutRectPx(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }
        // Android 11 (Infinix Smart 6): Display.getCutout() belum ada.
        // Baca rootWindowInsets dari view yang sudah terpasang sebagai fallback.
        if (::root.isInitialized) {
            val cutout = root.rootWindowInsets?.displayCutout
            if (cutout != null && cutout.boundingRects.isNotEmpty()) {
                return cutout.boundingRects.map { rect ->
                    CutoutRectPx(rect.left, rect.top, rect.right, rect.bottom)
                }
            }
        }
        return lastCutoutRects
    }

    private fun updateLayout() {
        if (!::root.isInitialized || !attached) return
        val density = resources.displayMetrics.density
        fun dp(value: Float) = (value * density).toInt()
        val screenWidth = screenWidthPx()
        val rects = currentCutoutRects()
        if (rects.isNotEmpty()) lastCutoutRects = rects
        val mode = CutoutProfile.classify(screenWidth, density, rects)
        val calibration = Calibration.get(this)
        val topmost = CutoutProfile.topmost(rects)

        val widthPx: Int
        val heightPx: Int
        var xPx: Int
        var yPx: Int

        when (mode) {
            PillMode.OVER_CUTOUT -> {
                val rect = topmost!!
                // Terukur di Redmi: rect 56x94px. Pill harus ter-center vertikal
                // pada kamera dan selebar rect + ruang teks kiri/kanan.
                // 104dp (bukan 84dp): di 84dp teks jam "16:21" terpotong jadi "16:2"
                // karena ruang kiri hanya ~76px untuk 5 karakter @13sp (teramati di screenshot Fase 0).
                widthPx = rect.widthPx + dp(104f)
                heightPx = if (expanded) dp(104f) else maxOf(rect.heightPx, dp(30f))
                xPx = (rect.centerXPx - widthPx / 2f).toInt()
                yPx = if (expanded) {
                    rect.bottom + dp(6f)
                } else {
                    rect.top + (rect.heightPx - heightPx) / 2
                }
                spacer.layoutParams = LinearLayout.LayoutParams(rect.widthPx, 1)
            }

            PillMode.BELOW_CUTOUT -> {
                val rect = topmost!!
                widthPx = minOf(dp(210f), screenWidth - dp(16f))
                heightPx = if (expanded) dp(104f) else dp(36f)
                xPx = (screenWidth - widthPx) / 2
                yPx = rect.bottom + dp(6f)
                spacer.layoutParams = LinearLayout.LayoutParams(dp(10f), 1)
            }

            PillMode.FLOATING_TOP -> {
                widthPx = minOf(dp(210f), screenWidth - dp(16f))
                heightPx = if (expanded) dp(104f) else dp(36f)
                xPx = (screenWidth - widthPx) / 2
                yPx = lastInsetTopPx + dp(8f)
                spacer.layoutParams = LinearLayout.LayoutParams(dp(10f), 1)
            }
        }

        xPx += dp(calibration.dxDp.toFloat())
        yPx += dp(calibration.dyDp.toFloat())
        layoutParams.width = widthPx
        layoutParams.height = heightPx
        layoutParams.x = xPx
        layoutParams.y = yPx.coerceAtLeast(0)
        runCatching { windowManager.updateViewLayout(root, layoutParams) }
    }

    private fun updateTexts() {
        if (!::leftText.isInitialized) return
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val battery = if (batteryPercent >= 0) "$batteryPercent%" else ""
        leftText.text = time
        rightText.text = battery
    }
}
