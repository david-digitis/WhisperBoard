// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.R

private const val CHANNEL_ID = "dictation_model"
private const val NOTIFICATION_ID = 0x5768

/**
 * Foreground service that only exists to keep this process, and with it the model held by
 * [ParakeetHolder], alive while another keyboard is in use. Opt-in ("keep the model loaded"),
 * costs the model's memory and a permanent notification. Started or stopped by [sync].
 */
class ModelKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        Thread({ ParakeetHolder.get(this) }, "ParakeetPreload").start()
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.dictation_keep_loaded_channel), NotificationManager.IMPORTANCE_MIN)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic_action_bar)
            .setContentTitle(getString(R.string.dictation_keep_loaded_notification))
            .setContentText(getString(R.string.dictation_keep_loaded_summary_short))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

    companion object {
        /** Starts the service when the setting is on and a model is installed, stops it otherwise. */
        @JvmStatic
        fun sync(context: Context) {
            val app = context.applicationContext
            val wanted = DictationPrefs(app).keepModelLoaded && SherpaModelManager(app).isInstalled()
            val intent = Intent(app, ModelKeepAliveService::class.java)
            if (wanted) ContextCompat.startForegroundService(app, intent) else app.stopService(intent)
        }
    }
}
