package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.model.SchoolConfig
import com.example.util.TimeAndLocationUtils
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

object G7kaihAlarmScheduler {
    const val CHANNEL_ID = "g7kaih_reminders"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    private const val REQ_MORNING = 3101
    private const val REQ_DZUHUR = 3102
    private const val REQ_NIGHT = 3103

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat G7KAIH & Presensi",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alarm dan pengingat harian 7 Kebiasaan Anak Indonesia Hebat UPT SMPN 3 Ponggok"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleFromConfig(context: Context, config: SchoolConfig) {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        cancelAlarm(context, alarmManager, REQ_MORNING)
        cancelAlarm(context, alarmManager, REQ_DZUHUR)
        cancelAlarm(context, alarmManager, REQ_NIGHT)

        if (!config.g7kaihReminderEnabled) return

        scheduleDaily(
            context = context,
            alarmManager = alarmManager,
            reqCode = REQ_MORNING,
            hhmm = config.g7kaihMorningAlarmTime,
            title = "G7KAIH: Bangun Pagi & Shalat Subuh",
            body = "Ayo bangun pagi, beribadah, dan catat kebiasaan hebatmu hari ini!"
        )
        scheduleDaily(
            context = context,
            alarmManager = alarmManager,
            reqCode = REQ_DZUHUR,
            hhmm = config.dzuhurTime,
            title = "Pengingat Dzuhur & Makan Sehat",
            body = "Waktunya Shalat Dzuhur (${config.dzuhurTime}) dan mencatat makan siang bergizi."
        )
        scheduleDaily(
            context = context,
            alarmManager = alarmManager,
            reqCode = REQ_NIGHT,
            hhmm = config.g7kaihNightAlarmTime,
            title = "G7KAIH: Tidur Cepat",
            body = "Lengkapi catatan G7KAIH hari ini dan bersiap tidur tepat waktu."
        )
    }

    private fun scheduleDaily(
        context: Context,
        alarmManager: AlarmManager,
        reqCode: Int,
        hhmm: String,
        title: String,
        body: String
    ) {
        val totalMinutes = TimeAndLocationUtils.parseMinutes(hhmm) ?: return
        val hour = totalMinutes / 60
        val minute = totalMinutes % 60
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val intent = Intent(context, G7kaihAlarmReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        } catch (e: SecurityException) {
            Log.w("G7kaihAlarm", "Fallback inexact alarm: ${e.message}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, reqCode: Int) {
        val intent = Intent(context, G7kaihAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
        }
    }

    fun showNotificationNow(context: Context, id: Int, title: String, body: String) {
        ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()
        NotificationManagerCompat.from(context).notify(id, notif)
    }
}

class G7kaihAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(G7kaihAlarmScheduler.EXTRA_TITLE)
            ?: "Pengingat G7KAIH UPT SMPN 3 Ponggok"
        val body = intent.getStringExtra(G7kaihAlarmScheduler.EXTRA_BODY)
            ?: "Jangan lupa lengkapi kebiasaan G7KAIH Anda hari ini."
        val notifId = intent.getIntExtra(G7kaihAlarmScheduler.EXTRA_NOTIF_ID, 3100)
        G7kaihAlarmScheduler.showNotificationNow(context, notifId, title, body)

        // Reschedule for tomorrow
        CoroutineScope(Dispatchers.IO).launch {
            val cfg = AppDatabase.getInstance(context).schoolDao().getConfigOnce()?.toDomain()
            if (cfg != null) {
                G7kaihAlarmScheduler.scheduleFromConfig(context, cfg)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            CoroutineScope(Dispatchers.IO).launch {
                val cfg = AppDatabase.getInstance(context).schoolDao().getConfigOnce()?.toDomain()
                    ?: SchoolConfig()
                G7kaihAlarmScheduler.scheduleFromConfig(context, cfg)
            }
        }
    }
}

class G7kaihMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "UPT SMPN 3 Ponggok"
        val body = message.notification?.body ?: message.data["body"] ?: "Ada pengingat G7KAIH baru."
        G7kaihAlarmScheduler.showNotificationNow(
            this,
            (System.currentTimeMillis() % 100_000).toInt(),
            title,
            body
        )
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("G7kaihFCM", "FCM Token refreshed")
    }
}
