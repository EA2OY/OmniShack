package org.ea2oy.omnishack.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import org.ea2oy.omnishack.MainActivity

/**
 * Doze-immune Foreground Service owning live radio/audio/CAT session (ADR-009).
 * Exposes persistent status notification with 1-tap STOP TX safety action and guarantees cleanup on stop.
 */
class RadioForegroundService : LifecycleService() {

    companion object {
        const val CHANNEL_ID = "omnishack_radio_session"
        const val NOTIFICATION_ID = 7300
        const val ACTION_START = "org.ea2oy.omnishack.action.START_SESSION"
        const val ACTION_STOP = "org.ea2oy.omnishack.action.STOP_SESSION"
        const val ACTION_EMERGENCY_STOP_TX = "org.ea2oy.omnishack.action.EMERGENCY_STOP_TX"

        @Volatile
        var onEmergencyStopTxCallback: (() -> Unit)? = null

        fun start(context: Context) {
            val intent = Intent(context, RadioForegroundService::class.java).setAction(ACTION_START)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                // Ignore ForegroundServiceStartNotAllowedException when app starts from background
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, RadioForegroundService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_EMERGENCY_STOP_TX -> {
                onEmergencyStopTxCallback?.invoke()
            }
            ACTION_STOP -> {
                onEmergencyStopTxCallback?.invoke()
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                acquireWakeLock()
                val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    var t = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    if (hasMic) t = t or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    t
                } else {
                    0
                }
                val status = if (hasMic) {
                    "OmniShack activo · Audio/CAT y reloj FT8 protegidos contra Doze"
                } else {
                    "OmniShack activo · En espera de permiso de audio"
                }
                try {
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(status), fgsType)
                } catch (_: Exception) {
                    // Fallback to pure MEDIA_PLAYBACK on Android 14-17 if MICROPHONE FGS is restricted
                    try {
                        val fallbackType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                        } else 0
                        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(status), fallbackType)
                    } catch (_: Exception) {
                        releaseWakeLock()
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        onEmergencyStopTxCallback?.invoke()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OmniShack:RadioSession").also {
                it.setReferenceCounted(false)
                wakeLock = it
            }
            if (!wl.isHeld) {
                wl.acquire(8L * 60L * 60L * 1000L) // Up to 8h portable operating session
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Sesión de Radio OmniShack",
                NotificationManager.IMPORTANCE_LOW
            )
            mgr.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopTxIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RadioForegroundService::class.java).setAction(ACTION_EMERGENCY_STOP_TX),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_headset)
            .setContentTitle("OmniShack · En Servicio")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "STOP TX", stopTxIntent)
            .build()
    }
}
