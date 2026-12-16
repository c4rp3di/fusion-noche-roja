package com.nocheroja.app

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    /** Se incrementa en onResume para releer los permisos al volver de Ajustes. */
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

private val HUE_PRESETS = listOf("Rojo" to 0f, "Naranja" to 20f, "Ámbar" to 38f, "Verde" to 120f, "Azul" to 215f)

@Composable
private fun Screen(resumeTick: Int) {
    val ctx = LocalContext.current

    var on by remember { mutableStateOf(Engine.isRunning(ctx)) }
    var full by remember { mutableStateOf(Prefs.full(ctx)) }
    var schedOn by remember { mutableStateOf(Prefs.schedOn(ctx)) }
    var schedStart by remember { mutableStateOf(Prefs.schedStart(ctx)) }
    var schedEnd by remember { mutableStateOf(Prefs.schedEnd(ctx)) }
    var fade by remember { mutableStateOf(Prefs.fade(ctx)) }
    var restore by remember { mutableStateOf(Prefs.restore(ctx)) }
    var active by remember { mutableStateOf(Prefs.active(ctx)) }
    var prof by remember { mutableStateOf(Prefs.profile(ctx, Prefs.active(ctx))) }
    var names by remember { mutableStateOf(List(Prefs.COUNT) { Prefs.profile(ctx, it).name }) }
    var message by remember { mutableStateOf<String?>(null) }
    var localTick by remember { mutableStateOf(0) }

    // ---- verificación de permisos (se relee al volver a la app) ----
    val canOverlay = remember(resumeTick, localTick) { Settings.canDrawOverlays(ctx) }
    val notifOk = remember(resumeTick, localTick) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val a11yConnected = remember(resumeTick, localTick) { Engine.fullAvailable() }
    val a11yEnabled = remember(resumeTick, localTick) { isA11yEnabled(ctx) }
    val effectiveFull = full && a11yConnected
    val canActivate = canOverlay || a11yConnected
    val maxI = if (effectiveFull) Prefs.MAX_INTENSITY_FULL else Prefs.MAX_INTENSITY_STD
    val batteryOk = remember(resumeTick, localTick) {
        try { ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName) }
        catch (e: Exception) { false }
    }

    LaunchedEffect(resumeTick) {
        delay(800)
        localTick++
    }

    // Refleja en la pantalla cambios hechos desde el tile o la notificación
    DisposableEffect(Unit) {
        val sp = Prefs.sp(ctx)
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == Prefs.K_ON) on = Engine.isRunning(ctx)
        }
        sp.registerOnSharedPreferenceChangeListener(l)
        onDispose { sp.unregisterOnSharedPreferenceChangeListener(l) }
    }

    fun edit(p: Profile) {
        prof = p
        Prefs.saveProfile(ctx, active, p)
        names = names.toMutableList().also { it[active] = p.name }
    }

    fun select(i: Int) {
        active = i
        Prefs.setActive(ctx, i)
        prof = Prefs.profile(ctx, i)
    }

    /** Guarda la programación, recoloca las alarmas y, si ya estamos dentro del tramo, enciende el filtro. */
    fun applySchedule() {
        Prefs.setSchedOn(ctx, schedOn)
        Prefs.setSchedStart(ctx, schedStart)
        Prefs.setSchedEnd(ctx, schedEnd)
        Schedule.reschedule(ctx)
        if (schedOn && Schedule.inWindow(ctx) && !on && Engine.canRun(ctx) && Engine.start(ctx)) on = true
    }

    fun pickTime(initial: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(ctx, { _, h, m -> onPicked(h * 60 + m) }, initial / 60, initial % 60, true).show()
    }

    fun fmt(m: Int) = "%02d:%02d".format(m / 60, m % 60)

    fun activate() {
        if (Engine.start(ctx)) {
            on = true
        } else {
            on = false
            message = "No se pudo iniciar el filtro. Revisa los permisos."
        }
    }

    // En Android 13+ la notificación del filtro necesita permiso; el filtro funciona igual si se rechaza
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { activate() }
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        localTick++
        if (!granted) {
            // Android deja de mostrar el aviso tras rechazarlo dos veces: llevar a los ajustes de la app
            ctx.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            )
        }
    }

    fun toggle() {
        if (on) {
            OverlayService.stop(ctx)
            on = false
        } else if (!effectiveFull && !notifOk) {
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
            "Personaliza el filtro de pantalla. El tile de ajustes rápidos lo enciende y apaga con el perfil elegido aquí.",
            fontSize = 15.sp
        )

        // ---- interruptor principal ----
        Button(
            onClick = { toggle() },
            enabled = canActivate,
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) { Text(if (on) "Apagar filtro" else "Encender filtro", fontSize = 18.sp) }
        if (!canActivate) {
            Text("Concede «Mostrar sobre otras apps» o activa el servicio de accesibilidad (abajo) para poder encenderlo.", fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary)
        }

        // ---- perfiles ----
        SectionCard("Perfil activo (lo que aplica el tile)") {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                for (i in 0 until Prefs.COUNT) {
                    FilterChip(
                        selected = i == active,
                        onClick = { select(i) },
                        label = { Text(names[i]) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            OutlinedTextField(
                value = prof.name,
                onValueChange = { edit(prof.copy(name = it.take(20))) },
                label = { Text("Nombre del perfil") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // Vista previa: el filtro sobre un fondo claro
            Box(
                Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF2F2F2))
            ) {
                Box(Modifier.matchParentSize().background(Color(prof.overlayColor()).copy(alpha = prof.intensity)))
                Text("Vista previa", color = Color.Black, modifier = Modifier.align(Alignment.Center))
            }
        }

        // ---- color ----
        SectionCard("Color") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HUE_PRESETS.forEach { (label, h) ->
                    val selected = prof.hue == h && prof.sat >= 0.99f
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.hsv(h, 1f, 1f))
                                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color(0xFF5A2020), CircleShape)
                                .clickable { edit(prof.copy(hue = h, sat = 1f)) }
                        )
                        Text(label, fontSize = 11.sp)
                    }
                }
            }
            Text("Tono: ${prof.hue.toInt()}°", fontWeight = FontWeight.Medium)
            Box(
                Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(
                    Brush.horizontalGradient(List(7) { Color.hsv(it * 60f, 1f, 1f) })
                )
            )
            Slider(value = prof.hue, onValueChange = { edit(prof.copy(hue = it)) }, valueRange = 0f..360f)
            Text("Saturación: ${(prof.sat * 100).toInt()}%  (menos = más claro)", fontWeight = FontWeight.Medium)
            Slider(value = prof.sat, onValueChange = { edit(prof.copy(sat = it)) }, valueRange = 0.2f..1f)
        }

        // ---- intensidad y brillo ----
        SectionCard("Intensidad y brillo") {
            Text("Intensidad del filtro: ${(prof.intensity * 100).toInt()}%", fontWeight = FontWeight.Medium)
            Slider(
                value = prof.intensity.coerceAtMost(maxI),
                onValueChange = { edit(prof.copy(intensity = it)) },
                valueRange = Prefs.MIN_INTENSITY..maxI
            )
            Text("Brillo del filtro: ${(prof.brightness * 100).toInt()}%", fontWeight = FontWeight.Medium)
            Slider(
                value = prof.brightness,
                onValueChange = { edit(prof.copy(brightness = it)) },
                valueRange = Prefs.MIN_BRIGHTNESS..1f
            )
            Text(
                if (prof.dim >= 0.995f) "Brillo de la pantalla: sin cambios" else "Brillo de la pantalla: ${(prof.dim * 100).toInt()}%",
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = prof.dim,
                onValueChange = { edit(prof.copy(dim = if (it >= 0.97f) 1f else it)) },
                valueRange = 0.01f..1f
            )
            Text(
                "Baja el brillo real de la pantalla mientras el filtro está encendido, para tener aún más oscuridad (no hace falta tocar el brillo del sistema). " +
                    "Es un valor fijo: en 1 % la pantalla está lo más oscura posible, y si el brillo del sistema ya es menor, este valor lo subiría. Arrastra al máximo para no cambiarlo.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (effectiveFull) "Bajar el brillo del filtro oscurece la pantalla."
                else "En modo normal la intensidad máxima es del 80 %: Android no deja pasar los toques a otras apps si la capa es más opaca. Con el modo completo llega al 95 %. Bajar el brillo oscurece la pantalla.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = {
                Prefs.resetProfile(ctx, active)
                prof = Prefs.profile(ctx, active)
                names = names.toMutableList().also { it[active] = prof.name }
            }, modifier = Modifier.fillMaxWidth()) { Text("Restablecer este perfil") }
        }

        // ---- cobertura: barras del sistema ----
        SectionCard("Cobertura de pantalla") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Cubrir también la barra de estado y los botones", fontWeight = FontWeight.Medium)
                    Text(
                        "Sin esto, Android deja esas zonas sin teñir. Usa un servicio de accesibilidad que solo dibuja el filtro; no lee nada de la pantalla.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = full, onCheckedChange = { v ->
                    full = v
                    Prefs.setFull(ctx, v)
                    if (on) { // reiniciar con la capa del nuevo modo
                        Engine.stop(ctx)
                        if (Engine.canRun(ctx) && Engine.start(ctx)) on = true else on = false
                    }
                })
            }
            Text(
                when {
                    effectiveFull -> "Modo actual: completo (cubre barras)."
                    full && a11yEnabled -> "El servicio está activado pero aún no conectado. Espera unos segundos o desactívalo y vuélvelo a activar."
                    full -> "Modo actual: normal. Falta activar el servicio de accesibilidad."
                    else -> "Modo actual: normal (las barras no se tiñen)."
                },
                fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary
            )
            if (full && !a11yConnected) {
                Button(onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }, modifier = Modifier.fillMaxWidth()) { Text("Abrir ajustes de accesibilidad") }
                Text(
                    "Busca «Noche Roja (cubrir barras)» en «Apps instaladas» o «Servicios descargados» y actívalo. " +
                        "Si Android lo bloquea («ajuste restringido»): Ajustes de la app → ⋮ arriba a la derecha → «Permitir ajustes restringidos», y vuelve a intentarlo. " +
                        "Si cierras la app a la fuerza hay que reactivarlo.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- automatización ----
        SectionCard("Automatización") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Programar encendido y apagado", fontWeight = FontWeight.Medium)
                    Text("Todos los días en este horario.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = schedOn, onCheckedChange = { schedOn = it; applySchedule() })
            }
            if (schedOn) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { pickTime(schedStart) { schedStart = it; applySchedule() } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Enciende: ${fmt(schedStart)}") }
                    OutlinedButton(
                        onClick = { pickTime(schedEnd) { schedEnd = it; applySchedule() } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Apaga: ${fmt(schedEnd)}") }
                }
                Text(
                    "El tramo puede cruzar la medianoche. Si lo enciendes o apagas a mano, la programación sigue con el siguiente cambio de hora.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Transición suave", fontWeight = FontWeight.Medium)
                    Text("Fundido de un par de segundos al encender y apagar.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = fade, onCheckedChange = { fade = it; Prefs.setFade(ctx, it) })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Recordar estado tras reiniciar", fontWeight = FontWeight.Medium)
                    Text("Si estaba encendido al apagar el móvil, vuelve a encenderse. Con programación activa manda el horario.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = restore, onCheckedChange = { restore = it; Prefs.setRestore(ctx, it) })
            }
        }

        // ---- tile ----
        SectionCard("Tile en ajustes rápidos") {
            if (Build.VERSION.SDK_INT >= 33) {
                Button(onClick = { requestTile(ctx) { message = it } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Mostrar «Noche roja» en ajustes rápidos")
                }
            }
            Text(
                "A mano: baja el panel de ajustes rápidos, pulsa el lápiz (editar) y arrastra «Noche roja» a los tiles activos. " +
                    "Mantener pulsado el tile abre esta pantalla.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            message?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary) }
        }

        // ---- permisos ----
        SectionCard("Permisos") {
            PermRow(
                title = "Mostrar sobre otras apps",
                desc = "Necesario para el modo normal. No hace falta si usas el servicio de accesibilidad.",
                ok = canOverlay, required = !a11yConnected, actionLabel = "Conceder"
            ) {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            }
            PermRow(
                title = "Servicio de accesibilidad",
                desc = "Recomendado: cubre también la barra de estado y los botones del sistema.",
                ok = a11yConnected, required = false, actionLabel = "Activar"
            ) { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            if (Build.VERSION.SDK_INT >= 33) {
                PermRow(
                    title = "Notificaciones",
                    desc = "Recomendado en modo normal: aviso del filtro activo con botón para apagarlo.",
                    ok = notifOk, required = false, actionLabel = "Conceder"
                ) { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            PermRow(
                title = "Sin restricciones de batería",
                desc = "Recomendado: evita que el sistema cierre el filtro.",
                ok = batteryOk, required = false, actionLabel = "Permitir"
            ) {
                try {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    )
                } catch (e: Exception) {
                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
            Text(
                "En Xiaomi, si el filtro se apaga solo: en los ajustes de la app activa «Inicio automático» y pon el ahorro de batería en «Sin restricciones».",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                )
            }, modifier = Modifier.fillMaxWidth()) { Text("Abrir ajustes de la app") }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun PermRow(title: String, desc: String, ok: Boolean, required: Boolean, actionLabel: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val mark = if (ok) "✓" else if (required) "✗" else "•"
            Text("$mark  $title", fontWeight = FontWeight.Medium)
            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!ok) OutlinedButton(onClick = onAction) { Text(actionLabel) }
        else Text("Listo", fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary)
    }
}

private fun isA11yEnabled(ctx: Context): Boolean {
    val cn = ComponentName(ctx, NightAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    return enabled.split(':').any {
        it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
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
