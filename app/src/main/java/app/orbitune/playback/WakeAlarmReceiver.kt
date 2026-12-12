package app.orbitune.playback

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.orbitune.MainActivity
import app.orbitune.OrbiTuneApp
import app.orbitune.R
import app.orbitune.data.model.WakeAlarmConfig
import java.util.Calendar

class WakeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val fadeInSec = intent?.getIntExtra(EXTRA_WAKE_FADE_SEC, 30) ?: 30

        ensureWakeNotificationChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WAKE_ALARM_TRIGGERED, true)
            putExtra(EXTRA_WAKE_FADE_SEC, fadeInSec)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_WAKE_LAUNCH,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, WAKE_ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_orbitune)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Wake-Up Music Alarm")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(WAKE_NOTIFICATION_ID, notification)
        }

        val app = context.applicationContext as? OrbiTuneApp
        if (app != null && app.isInitialized) {
            app.playbackManager.startGentleWakePlayback(fadeInSec)
        } else {
            runCatching {
                val svcIntent = Intent(context, OrbiTunePlaybackService::class.java).apply {
                    action = OrbiTunePlaybackService.ACTION_WAKE_ALARM_START
                    putExtra(OrbiTunePlaybackService.EXTRA_WAKE_FADE_SEC, fadeInSec)
                }
                context.startService(svcIntent)
            }
        }
    }

    companion object {
        const val WAKE_ALARM_CHANNEL_ID = "orbitune_wake_alarm"
        const val WAKE_NOTIFICATION_ID = 7710
        const val REQUEST_CODE_WAKE_ALARM = 7711
        const val REQUEST_CODE_WAKE_LAUNCH = 7712
        const val EXTRA_WAKE_ALARM_TRIGGERED = "orbitune_wake_alarm_triggered"
        const val EXTRA_WAKE_FADE_SEC = "orbitune_wake_fade_sec"

        fun computeNextAlarmTriggerMillis(
            hour: Int,
            minute: Int,
            nowMillis: Long = System.currentTimeMillis(),
        ): Long {
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, safeHour)
                set(Calendar.MINUTE, safeMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return cal.timeInMillis
        }

        fun scheduleWakeAlarm(context: Context, config: WakeAlarmConfig): Long? {
            if (!config.enabled) {
                cancelWakeAlarm(context)
                return null
            }
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
            val triggerAt = computeNextAlarmTriggerMillis(config.hour, config.minute)
            val intent = Intent(context, WakeAlarmReceiver::class.java).apply {
                putExtra(EXTRA_WAKE_FADE_SEC, config.fadeInSec)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_WAKE_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
            return triggerAt
        }

        fun cancelWakeAlarm(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, WakeAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_WAKE_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching { alarmManager.cancel(pi) }
        }

        private fun ensureWakeNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (nm.getNotificationChannel(WAKE_ALARM_CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        WAKE_ALARM_CHANNEL_ID,
                        "Wake-Up Alarm",
                        NotificationManager.IMPORTANCE_HIGH,
                    )
                    nm.createNotificationChannel(channel)
                }
            }
        }
    }
}
