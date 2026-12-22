
package com.example.dailytrafficstatus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        if (intent.action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        // 检查是否已经获得悬浮窗权限
        if (!Settings.canDrawOverlays(context)) {
            return
        }

        try {
            val serviceIntent = Intent(
                context,
                TrafficOverlayService::class.java
            )

            // Android 8.0 及以上启动前台服务
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }

        } catch (_: Exception) {
            // 系统限制启动时不让程序崩溃
        }
    }
}
