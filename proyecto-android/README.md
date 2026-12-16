# Noche Roja — filtro rojo nocturno con tile de ajustes rápidos (Android nativo)

Misma estructura que Day0, compatible con Fusion: AGP 8.5.0 · Kotlin 1.9.24 · Compose · Gradle 8.7 · compileSdk 34 · minSdk 26.
Paquete: `com.nocheroja.app`. Sin red, sin dependencias externas salvo Compose/AndroidX.

## Qué hace
- Tile «Noche roja» en ajustes rápidos: un toque enciende/apaga el filtro con el perfil activo (no intercepta toques).
- Al abrir la app aparece el panel de configuración: 4 perfiles editables (nombre, tono, saturación, intensidad, brillo) con vista previa, atajos de color, botón para mostrar el tile y verificación de permisos (superposición, notificaciones, batería).
- Los cambios se aplican en vivo. El perfil activo es el que usa el tile.
- Servicio en primer plano con notificación y botón «Apagar».

## Primera vez
1. Abre la app y concede «Mostrar sobre otras apps».
2. Pulsa «Añadir «Noche roja» al panel» (o, a mano: panel de ajustes rápidos → lápiz → arrastra el tile).
3. Desde entonces solo usas el tile.

## Notas
- La opacidad máxima es 0,8: Android 12+ bloquea los toques hacia otras apps si una superposición es más opaca.
- Si el sistema no deja iniciar el servicio desde el tile, el tile abre la app para encenderlo desde allí.
