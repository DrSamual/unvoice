package com.example.unvoice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Foreground service keeping microphone capture legally active during ongoing voice calls
 * (Android 14+ foregroundServiceType="microphone"). Always stopped immediately when a call ends.
 */
class VoiceCallService : Service() {

    companion object {
        private const val CHANNEL_ID = "unvoice_active_call"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.unvoice.action.START_CALL"
        const val ACTION_STOP = "com.example.unvoice.action.STOP_CALL"
        const val ACTION_UPDATE_STATUS = "com.example.unvoice.action.UPDATE_STATUS"
        const val ACTION_END_FROM_NOTIFICATION = "com.example.unvoice.action.END_FROM_NOTIFICATION"
        const val EXTRA_PARTNER = "extra_partner"
        const val EXTRA_STATUS = "extra_status"
        const val EXTRA_MUTED = "extra_muted"

        @Volatile
        var onEndCallRequested: (() -> Unit)? = null

        fun start(context: Context, partnerAlias: String, status: String, muted: Boolean) {
            val intent = Intent(context, VoiceCallService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PARTNER, partnerAlias)
                putExtra(EXTRA_STATUS, status)
                putExtra(EXTRA_MUTED, muted)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun update(context: Context, partnerAlias: String, status: String, muted: Boolean) {
            val intent = Intent(context, VoiceCallService::class.java).apply {
                action = ACTION_UPDATE_STATUS
                putExtra(EXTRA_PARTNER, partnerAlias)
                putExtra(EXTRA_STATUS, status)
                putExtra(EXTRA_MUTED, muted)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceCallService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        when (intent?.action) {
            ACTION_END_FROM_NOTIFICATION -> {
                onEndCallRequested?.invoke()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_STATUS -> {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        intent.getStringExtra(EXTRA_PARTNER) ?: "Anonymous Voice",
                        intent.getStringExtra(EXTRA_STATUS) ?: "Connected",
                        intent.getBooleanExtra(EXTRA_MUTED, false)
                    )
                )
            }
            else -> {
                val notification = buildNotification(
                    intent?.getStringExtra(EXTRA_PARTNER) ?: "Anonymous Voice",
                    intent?.getStringExtra(EXTRA_STATUS) ?: "Connecting…",
                    intent?.getBooleanExtra(EXTRA_MUTED, false) ?: false
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        } else 0
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.call_notification_channel),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.call_notification_channel_desc)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(partnerAlias: String, status: String, muted: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val endIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceCallService::class.java).apply { action = ACTION_END_FROM_NOTIFICATION },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val micLabel = if (muted) "Mic muted" else "Mic active"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.call_notification_title))
            .setContentText("$partnerAlias • $status • $micLabel")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.call_notification_end), endIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
