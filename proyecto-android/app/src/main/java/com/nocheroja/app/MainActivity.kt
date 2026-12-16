package com.nocheroja.app

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    /** Se incrementa en onResume para releer el permiso de superposición al volver de Ajustes. */
    private var resumeTick by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NocheTheme { Screen(resumeTick) } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

@Composable
private fun Screen(resumeTick: Int) {
    val ctx = LocalContext.current

    var on by remember { mutableStateOf(Prefs.isOn(ctx)) }
    var intensity by remember { mutableStateOf(Prefs.intensity(ctx)) }
    var brightness by remember { mutableStateOf(Prefs.brightness(ctx)) }
    var message by remember { mutableStateOf<String?>(null) }

    // El permiso se vuelve a leer cada vez que la actividad se reanuda
    val canOverlay = remember(resumeTick) { Settings.canDrawOverlays(ctx) }

    // Refleja en la pantalla cambios hechos desde el tile o la notificación
    DisposableEffect(Unit) {
        val sp = Prefs.sp(ctx)
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == Prefs.K_ON) on = Prefs.isOn(ctx)
        }
        sp.registerOnSharedPreferenceChangeListener(l)
        onDispose { sp.unregisterOnSharedPreferenceChangeListener(l) }
    }

    fun activate() {
        Prefs.setOn(ctx, true)
        on = true
        try {
            OverlayService.start(ctx)
        } catch (e: Exception) {
            Prefs.setOn(ctx, false)
            on = false
            message = "No se pudo iniciar el filtro: ${e.message}"
        }
    }

    // En Android 13+ la notificación del filtro necesita permiso; el filtro funciona igual si se rechaza
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { activate() }

    fun toggle() {
        if (on) {
            OverlayService.stop(ctx)
            on = false
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            activate()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Noche Roja", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(
            "Filtro rojo sobre toda la pantalla para conservar la visión nocturna. Se enciende y apaga desde el panel de ajustes rápidos.",
            fontSize = 15.sp
        )

        if (!canOverlay) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Falta un permiso", fontWeight = FontWeight.Bold)
                    Text(
                        "Para dibujar el filtro sobre otras apps hay que activar «Mostrar sobre otras apps» para Noche Roja.",
                        fontSize = 14.sp
                    )
                    Button(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }, modifier = Modifier.fillMaxWidth()) { Text("Conceder permiso") }
                }
            }
        }

        Button(
            onClick = { toggle() },
            enabled = canOverlay,
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) { Text(if (on) "Apagar filtro" else "Encender filtro", fontSize = 18.sp) }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp)) {
                Text("Intensidad del rojo: ${(intensity * 100).toInt()}%", fontWeight = FontWeight.Medium)
                Slider(
                    value = intensity,
                    onValueChange = { intensity = it; Prefs.setIntensity(ctx, it) },
                    valueRange = Prefs.MIN_INTENSITY..Prefs.MAX_INTENSITY
                )
                Spacer(Modifier.height(8.dp))
                Text("Brillo del filtro: ${(brightness * 100).toInt()}%", fontWeight = FontWeight.Medium)
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it; Prefs.setBrightness(ctx, it) },
                    valueRange = Prefs.MIN_BRIGHTNESS..1f
                )
                Text(
                    "El máximo está limitado al 80 % porque Android no deja pasar los toques a otras apps si una capa es más opaca.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Acceso en ajustes rápidos", fontWeight = FontWeight.Bold)
                if (Build.VERSION.SDK_INT >= 33) {
                    OutlinedButton(onClick = { requestTile(ctx) { message = it } }, modifier = Modifier.fillMaxWidth()) {
                        Text("Añadir «Noche roja» al panel")
                    }
                }
                Text(
                    "Si no aparece: baja el panel de ajustes rápidos, pulsa el lápiz (editar) y arrastra «Noche roja» a los tiles activos.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        message?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary) }
    }
}

private fun requestTile(ctx: Context, report: (String) -> Unit) {
    if (Build.VERSION.SDK_INT < 33) return
    try {
        val sbm = ctx.getSystemService(StatusBarManager::class.java)
        sbm.requestAddTileService(
            ComponentName(ctx, NightTileService::class.java),
            ctx.getString(R.string.tile_label),
            Icon.createWithResource(ctx, R.drawable.ic_tile),
            ctx.mainExecutor
        ) { result ->
            report(
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Tile añadido."
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "El tile ya estaba en el panel."
                    else -> "No se añadió el tile. Puedes hacerlo a mano desde el lápiz del panel."
                }
            )
        }
    } catch (e: Exception) {
        report("No se pudo pedir el tile. Añádelo a mano desde el lápiz del panel.")
    }
}
