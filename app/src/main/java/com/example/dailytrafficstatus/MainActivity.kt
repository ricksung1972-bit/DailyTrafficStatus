
package com.example.dailytrafficstatus

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.app.usage.NetworkStatsManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var amountInput: EditText

    private val prefs by lazy {
        getSharedPreferences("traffic_settings", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 30, 28, 28)
        }

        root.addView(TextView(this).apply {
            text = "Daily Traffic Status"
            textSize = 24f
            setTextColor(0xFF172033.toInt())
        })

        root.addView(TextView(this).apply {
            text = "今日移动数据统计及套餐剩余流量管理"
            textSize = 15f
            setPadding(0, 16, 0, 18)
        })

        root.addView(TextView(this).apply {
            text = "输入运营商 APP 查询到的当前剩余流量（MB）："
            textSize = 15f
        })

        amountInput = EditText(this).apply {
            hint = "例如：500"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            textSize = 20f
            setSingleLine(true)
        }

        root.addView(amountInput)

        root.addView(makeButton("保存套餐剩余流量") {
            saveTrafficAmount()
        })

        root.addView(TextView(this).apply {
            text = "低流量保护：剩余流量 ≤ 50 MB 时发出提醒。"
            textSize = 14f
            setPadding(0, 18, 0, 18)
        })

        status = TextView(this).apply {
            textSize = 14f
            setPadding(0, 8, 0, 18)
        }
        root.addView(status)

        root.addView(makeButton("1. 授予使用情况访问权限") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })

        root.addView(makeButton("2. 授予悬浮窗权限") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        })

        root.addView(makeButton("启动顶部流量显示") {
            startOverlay()
        })

        root.addView(makeButton("关闭顶部流量显示") {
            stopService(Intent(this, TrafficOverlayService::class.java))
            Toast.makeText(this, "已请求关闭显示", Toast.LENGTH_SHORT).show()
            refreshStatus()
        })

        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                100
            )
        }

        refreshStatus()
    }

    private fun makeButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        }
    }

    private fun todayStart(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun dateKey(time: Long): String {
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(time))
    }

    private fun queryTodayMobileBytes(): Long? {
        return try {
            val manager = getSystemService(
                Context.NETWORK_STATS_SERVICE
            ) as NetworkStatsManager

            val bucket = manager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                todayStart(),
                System.currentTimeMillis()
            )

            bucket.rxBytes + bucket.txBytes
        } catch (_: Exception) {
            null
        }
    }

    private fun saveTrafficAmount() {
        val mb = amountInput.text.toString().trim().toDoubleOrNull()

        if (mb == null || mb <= 0 || mb > 100000000.0) {
            Toast.makeText(this, "请输入有效的 MB 数值", Toast.LENGTH_LONG).show()
            return
        }

        val currentTodayBytes = queryTodayMobileBytes()

        if (currentTodayBytes == null) {
            Toast.makeText(
                this,
                "无法读取移动数据统计，请检查使用情况访问权限",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val now = System.currentTimeMillis()
        val initialBytes = (mb * 1024.0 * 1024.0).toLong()

        prefs.edit()
            .putLong("initial_bytes", initialBytes)
            .putLong("remaining_bytes", initialBytes)
            .putLong("last_today_bytes", currentTodayBytes)
            .putLong("last_sample_time", now)
            .putString("last_date_key", dateKey(now))
            .putBoolean("baseline_set", true)
            .putBoolean("protection_triggered", false)
            .apply()

        Toast.makeText(
            this,
            "已保存剩余流量：${DecimalFormat("0.0").format(mb)} MB",
            Toast.LENGTH_LONG
        ).show()

        refreshStatus()
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE)
                as AppOpsManager

        @Suppress("DEPRECATION")
        val mode = appOps.checkOpNoThrow(
            "android:get_usage_stats",
            android.os.Process.myUid(),
            packageName
        )

        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "请先授予悬浮窗权限", Toast.LENGTH_LONG).show()
            return
        }

        if (!hasUsageAccess()) {
            Toast.makeText(this, "请先授予使用情况访问权限", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            return
        }

        val intent = Intent(this, TrafficOverlayService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        Toast.makeText(this, "顶部流量显示已启动", Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        val configured = prefs.getBoolean("baseline_set", false)
        val remaining = prefs.getLong("remaining_bytes", 0L)
        val triggered = prefs.getBoolean("protection_triggered", false)

        val packageStatus = if (configured) {
            "预计套餐剩余：${DecimalFormat("0.0").format(remaining / 1048576.0)} MB"
        } else {
            "尚未设置套餐剩余流量"
        }

        status.text =
            "使用情况访问权限：${if (hasUsageAccess()) "已授权" else "未授权"}\n" +
            "悬浮窗权限：${if (Settings.canDrawOverlays(this)) "已授权" else "未授权"}\n" +
            "$packageStatus\n" +
            "低流量保护：${if (triggered) "已触发" else "未触发"}"
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }
}
