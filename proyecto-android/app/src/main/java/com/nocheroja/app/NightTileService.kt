package com.nocheroja.app

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Tile de ajustes rápidos: enciende/apaga el filtro rojo nocturno. */
class NightTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { toggle() } else toggle()
    }

    private fun toggle() {
        if (!Settings.canDrawOverlays(this)) {
            openApp() // falta el permiso "Mostrar sobre otras apps": se concede desde la app
            return
        }
        if (Prefs.isOn(this)) {
            OverlayService.stop(this)
        } else {
            Prefs.setOn(this, true)
            try {
                OverlayService.start(this)
            } catch (e: Exception) {
                Prefs.setOn(this, false)
                openApp()
            }
        }
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        val on = Prefs.isOn(this) && Settings.canDrawOverlays(this)
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (on) "Activada" else "Apagada"
        t.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            startActivityAndCollapse(i)
        }
    }
}
