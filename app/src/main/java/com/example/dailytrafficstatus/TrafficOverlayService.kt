
package com.example.dailytrafficstatus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import java.text.DecimalFormat
import java.util.Calendar

class TrafficOverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var label: TextView? = null

    private var touchStartX = 0f
    private var touchStartY = 0f
    private var windowStartX = 0
    private var windowStartY = 0

    private val channelId = "daily_traffic_status"
    private val alertChannelId = "low_traffic_alert"

    private val prefs by lazy {
        getSharedPreferences("traffic_settings", Context.MODE_PRIVATE)
    }

    private val refreshTask = object : Runnable {
        override fun run() {
            updateLabel()
            handler.postDelayed(this, 10_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannels()
        startForeground(1001, buildNotification())

        if (Settings.canDrawOverlays(this)) {
            attachOverlay()
        }

        handler.post(refreshTask)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (label == null && Settings.canDrawOverlays(this)) {
            attachOverlay()
        }

        updateLabel()

        return START_STICKY
    }

    private fun attachOverlay() {

        if (label != null) return

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = getStatusBarHeight() + 2
        }

        label = TextView(this).apply {

            text = "今日 --"
            textSize = 12f
            setTextColor(Color.WHITE)
            setBackgroundColor(0xCC263238.toInt())
            setPadding(10, 4, 10, 4)
            elevation = 8f

            setOnTouchListener { view, event ->

                when (event.action) {

                    MotionEvent.ACTION_DOWN -> {
                        touchStartX = event.rawX
                        touchStartY = event.rawY
                        windowStartX = params.x
                        windowStartY = params.y
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = windowStartX +
                                (event.rawX - touchStartX).toInt()

                        params.y = windowStartY +
                                (event.rawY - touchStartY).toInt()

                        try {
                            windowManager?.updateViewLayout(view, params)
                        } catch (_: Exception) {
                        }

                        true
                    }

                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> true

                    else -> false
                }
            }
        }

        try {
            windowManager?.addView(label, params)
        } catch (_: Exception) {
            label = null
        }
    }

    private fun getStatusBarHeight(): Int {

        val resourceId = resources.getIdentifier(
            "status_bar_height",
            "dimen",
            "android"
        )

        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            24
        }
    }

    private fun updateLabel() {

        val now = System.currentTimeMillis()

        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayBytes = queryMobileBytes(todayStart, now)

        val baselineTime = prefs.getLong("baseline_time", 0L)
        val initialBytes = prefs.getLong("initial_bytes", 0L)

        var remainingBytes: Long? = null

        if (baselineTime > 0 && initialBytes > 0) {

            val usedSinceInput = queryMobileBytes(baselineTime, now)

            if (usedSinceInput != null) {
                remainingBytes = (initialBytes - usedSinceInput)
                    .coerceAtLeast(0L)

                checkLowTraffic(remainingBytes)
            }
        }

        val todayText = if (todayBytes != null) {
            formatBytes(todayBytes)
        } else {
            "--"
        }

        val remainingText = when {
            remainingBytes != null -> formatBytes(remainingBytes)
            baselineTime > 0 -> "暂不可用"
            else -> "未设置"
        }

        val displayText = "今日 $todayText | 剩余 $remainingText"

        label?.text = displayText

        val nm = getSystemService(NOTIFICATION_SERVICE)
                as NotificationManager

        nm.notify(1001, buildNotification(displayText))
    }

    // 查询指定时间段的手机移动数据上传 + 下载
    private fun queryMobileBytes(
        start: Long,
        end: Long
    ): Long? {

        if (end <= start) return 0L

        return try {

            val manager = getSystemService(
                Context.NETWORK_STATS_SERVICE
            ) as NetworkStatsManager

            val bucket = manager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                start,
                end
            )

            bucket.rxBytes + bucket.txBytes

        } catch (_: Exception) {
            null
        }
    }

    private fun checkLowTraffic(remainingBytes: Long) {

        val thresholdBytes = 50L * 1024L * 1024L

        if (remainingBytes > thresholdBytes) return

        val alreadyTriggered = prefs.getBoolean(
            "protection_triggered",
            false
        )

        if (alreadyTriggered) return

        // 先保存触发状态，避免重复提醒
        prefs.edit()
            .putBoolean("protection_triggered", true)
            .apply()

        showLowTrafficNotification(remainingBytes)
    }

    private fun showLowTrafficNotification(remainingBytes: Long) {

        val nm = getSystemService(NOTIFICATION_SERVICE)
                as NotificationManager

        val settingsIntent = if (Build.VERSION.SDK_INT >= 29) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            2001,
            settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, alertChannelId)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("移动数据流量不足！")
            .setContentText(
                "套餐预计剩余 ${formatBytes(remainingBytes)}，请关闭移动数据。"
            )
            .setStyle(
                Notification.BigTextStyle().bigText(
                    "套餐预计剩余 ${formatBytes(remainingBytes)}，" +
                    "已经达到 50 MB 保护阈值。Android 系统可能不允许普通 APP " +
                    "直接关闭移动数据，请点击下方按钮进入互联网设置。"
                )
            )
            .setPriority(Notification.PRIORITY_MAX)
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.ic_menu_manage,
                "打开互联网设置",
                pendingIntent
            )
            .build()

        nm.notify(1002, notification)
    }

    private fun formatBytes(bytes: Long): String {

        val mb = bytes / 1024.0 / 1024.0

        return if (mb >= 1024.0) {
            DecimalFormat("0.00").format(mb / 1024.0) + "GB"
        } else {
            DecimalFormat("0.0").format(mb) + "MB"
        }
    }

    private fun createNotificationChannels() {

        val nm = getSystemService(
            NOTIFICATION_SERVICE
        ) as NotificationManager

        nm.createNotificationChannel(
            NotificationChannel(
                channelId,
                "今日流量显示",
                NotificationManager.IMPORTANCE_LOW
            )
        )

        nm.createNotificationChannel(
            NotificationChannel(
                alertChannelId,
                "低流量保护警报",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
    }

    private fun buildNotification(
        content: String = "正在统计今日移动数据流量"
    ): Notification {

        return Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_sync_noanim)
            .setContentTitle("Daily Traffic Status")
            .setContentText(content)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {

        handler.removeCallbacks(refreshTask)

        try {
            label?.let {
                windowManager?.removeView(it)
            }
        } catch (_: Exception) {
        }

        label = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
