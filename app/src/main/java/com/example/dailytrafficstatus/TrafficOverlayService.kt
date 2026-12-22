
package com.example.dailytrafficstatus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.graphics.Color
import android.graphics.PixelFormat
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

    private val channelId = "daily_traffic_status"

    // 每10秒刷新一次
    private val refreshTask = object : Runnable {
        override fun run() {
            updateLabel()
            handler.postDelayed(this, 10_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()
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

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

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

            // 手指拖动悬浮窗
            setOnTouchListener { view, event ->

                when (event.action) {

                    MotionEvent.ACTION_DOWN -> {
                        view.setTag(
                            R.id.drag_start_x,
                            event.rawX
                        )
                        view.setTag(
                            R.id.drag_start_y,
                            event.rawY
                        )
                        view.setTag(
                            R.id.drag_window_x,
                            params.x
                        )
                        view.setTag(
                            R.id.drag_window_y,
                            params.y
                        )
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {

                        val startX =
                            view.getTag(R.id.drag_start_x) as Float

                        val startY =
                            view.getTag(R.id.drag_start_y) as Float

                        val windowX =
                            view.getTag(R.id.drag_window_x) as Int

                        val windowY =
                            view.getTag(R.id.drag_window_y) as Int

                        params.x =
                            windowX + (event.rawX - startX).toInt()

                        params.y =
                            windowY + (event.rawY - startY).toInt()

                        try {
                            windowManager?.updateViewLayout(
                                view,
                                params
                            )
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

    // 只统计手机移动数据
    private fun updateLabel() {

        val mobile = todayBytes(ConnectivityManager.TYPE_MOBILE)

        val text = "今日 ${formatBytes(mobile)}"

        label?.text = text

        val nm = getSystemService(NOTIFICATION_SERVICE)
                as NotificationManager

        nm.notify(1001, buildNotification(text))
    }

    // 今日移动网络上传 + 下载流量
    private fun todayBytes(networkType: Int): Long {

        return try {

            val manager = getSystemService(
                Context.NETWORK_STATS_SERVICE
            ) as NetworkStatsManager

            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val end = System.currentTimeMillis()

            val bucket = manager.querySummaryForDevice(
                networkType,
                null,
                start,
                end
            )

            bucket.rxBytes + bucket.txBytes

        } catch (_: Exception) {
            0L
        }
    }

    private fun formatBytes(bytes: Long): String {

        val mb = bytes / 1024.0 / 1024.0

        return if (mb >= 1024.0) {
            DecimalFormat("0.00").format(mb / 1024.0) + "GB"
        } else {
            DecimalFormat("0.0").format(mb) + "MB"
        }
    }

    private fun createNotificationChannel() {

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
    }

    private fun buildNotification(
        content: String = "正在统计今日移动数据流量"
    ): Notification {

        return Notification.Builder(this, channelId)
            .setSmallIcon(
                android.R.drawable.stat_notify_sync_noanim
            )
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
