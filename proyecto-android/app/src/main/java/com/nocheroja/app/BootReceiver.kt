package com.nocheroja.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Tras reiniciar (o cambiar la hora) se recuperan las alarmas y, si procede, el estado del filtro. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                Schedule.reschedule(context)
                Engine.restoreIfNeeded(context)
            }
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> Schedule.reschedule(context)
        }
    }
}
