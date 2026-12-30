package io.github.alexanderop.eisen.feature.habits.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen

const val ACTION_OPEN_HABITS = "io.github.alexanderop.eisen.habits.OPEN"
private const val ACTION_REMIND = "io.github.alexanderop.eisen.habits.REMIND"
private const val HABIT_CHANNEL = "habit_reminders"
private const val ALARM_ID = 8340
private const val NOTICE_ID = 8341

internal object HabitSystem {
    fun schedule(context: Context, at: Long?) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, HabitReceiver::class.java).setAction(ACTION_REMIND)
        if (at != null) intent.putExtra("at", at)
        val pending = PendingIntent.getBroadcast(context, ALARM_ID, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (at == null) manager.cancel(pending)
        // Habits are not time-critical alarms. Android can batch this with other work.
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    fun notify(context: Context, names: List<String>) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(HABIT_CHANNEL, context.getString(R.string.habit_reminders),
            NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_HABITS)
        val open = PendingIntent.getActivity(context, NOTICE_ID, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val line = names.joinToString(" · ")
        manager.notify(NOTICE_ID, NotificationCompat.Builder(context, HABIT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_eisen)
            .setContentTitle(context.getString(R.string.habit_reminders))
            .setContentText(line)
            .setStyle(NotificationCompat.BigTextStyle().bigText(line))
            .setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build())
    }
}

class HabitReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val msg = when (intent.action) {
            ACTION_REMIND -> Msg.Habits.Reminder(intent.getLongExtra("at", 0))
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED -> Msg.Habits.Reschedule
            else -> return
        }
        val pending = goAsync()
        Eisen.begin(context)
        Eisen.dispatch(msg)
        Eisen.afterOpen { pending?.finish() }
    }
}
