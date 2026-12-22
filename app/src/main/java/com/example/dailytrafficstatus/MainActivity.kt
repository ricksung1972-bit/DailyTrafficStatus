package com.example.dailytrafficstatus

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
        }
        root.addView(TextView(this).apply {
            text = "Daily Traffic Status"
            textSize = 24f
            setTextColor(0xFF172033.toInt())
        })
        root.addView(TextView(this).apply {
            text = "今日累计流量显示工具 · 版本 1.0\n\n请依次授予下方两项权限。流量数据由 Android 系统提供。"
            textSize = 16f
            setPadding(0, 20, 0, 20)
        })
        status = TextView(this).apply { textSize = 14f; setPadding(0, 8, 0, 18) }
        root.addView(status)
        root.addView(makeButton("1. 授予使用情况访问权限") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        root.addView(makeButton("2. 授予悬浮窗权限") {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
        })
        root.addView(makeButton("启动顶部流量显示") { startOverlay() })
        root.addView(makeButton("关闭顶部流量显示") {
            stopService(Intent(this, TrafficOverlayService::class.java))
            Toast.makeText(this, "已请求关闭显示", Toast.LENGTH_SHORT).show()
            refreshStatus()
        })
        root.addView(TextView(this).apply {
            text = "提示：悬浮数字会尽量放在屏幕顶部、系统状态栏下方。不同小米系统版本的状态栏布局和权限管理可能不同。"
            textSize = 13f
            setPadding(0, 24, 0, 0)
        })
        setContentView(root)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 8
        }
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = appOps.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName)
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
        startService(Intent(this, TrafficOverlayService::class.java))
        Toast.makeText(this, "顶部流量显示已启动", Toast.LENGTH_SHORT).show()
    }

    private fun refreshStatus() {
        status.text = "使用情况访问权限：${if (hasUsageAccess()) "已授权" else "未授权"}\n悬浮窗权限：${if (Settings.canDrawOverlays(this)) "已授权" else "未授权"}"
    }
}
