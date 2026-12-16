package com.nocheroja.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recibe las alarmas de encendido/apagado programado. No se exporta: solo la app puede lanzarlas. */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Schedule.ACTION_ON -> if (Engine.canRun(context) && !Engine.isRunning(context)) Engine.start(context)
            Schedule.ACTION_OFF -> if (Engine.isRunning(context)) Engine.stop(context)
        }
        Schedule.reschedule(context) // dejar preparada la siguiente alarma
    }
}
