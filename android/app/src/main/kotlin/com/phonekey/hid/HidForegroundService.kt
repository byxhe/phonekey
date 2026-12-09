package com.phonekey.hid

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.phonekey.PhoneKeyApp
import com.phonekey.ui.MainActivity

/**
 * Keeps the app in the foreground while it is a keyboard: Android unregisters a HID Device app
 * whose process drops below foreground-service importance.
 */
class HidForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "키보드 연결", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("톡닥 키보드 사용 중")
            .setContentText("다른 기기가 이 폰을 블루투스 키보드로 쓸 수 있습니다")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the app away frees Bluetooth HID for other apps.
        (application as PhoneKeyApp).hid.stop()
        stopSelf()
    }

    private companion object {
        const val CHANNEL_ID = "hid"
        const val NOTIFICATION_ID = 1
    }
}
