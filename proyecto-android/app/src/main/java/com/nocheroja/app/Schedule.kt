package com.nocheroja.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/** Encendido y apagado automáticos a diario con alarmas exactas. */
object Schedule {
    const val ACTION_ON = "com.nocheroja.app.SCHEDULE_ON"
    const val ACTION_OFF = "com.nocheroja.app.SCHEDULE_OFF"

    fun nowMinutes(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    /** ¿Estamos ahora dentro del tramo programado? Admite tramos que cruzan la medianoche (22:00 → 07:00). */
    fun inWindow(c: Context, now: Int = nowMinutes()): Boolean {
        val s = Prefs.schedStart(c)
        val e = Prefs.schedEnd(c)
        return when {
            s == e -> false
            s < e -> now in s until e
            else -> now >= s || now < e
        }
    }

    fun reschedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi(c, ACTION_ON))
        am.cancel(pi(c, ACTION_OFF))
        if (!Prefs.schedOn(c) || Prefs.schedStart(c) == Prefs.schedEnd(c)) return
        set(am, nextTime(Prefs.schedStart(c)), pi(c, ACTION_ON))
        set(am, nextTime(Prefs.schedEnd(c)), pi(c, ACTION_OFF))
    }

    private fun set(am: AlarmManager, at: Long, pi: PendingIntent) {
        try {
            val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun nextTime(minutes: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, minutes / 60)
        cal.set(Calendar.MINUTE, minutes % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis() + 1000) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun pi(c: Context, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            c, if (action == ACTION_ON) 10 else 11,
            Intent(c, ScheduleReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
