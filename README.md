# Vértice: shooter 3D horizontal para Android (v0.3)

Java + OpenGL ES 3.0, sin librerías externas ni editor visual. Mínimo Android 8.0 (API 26).

## Obtener el APK

Cada cambio en `main` publica `vertice.apk` en *Releases*. Para compilar en un PC (SDK de Android
y JDK 17): `./gradlew :app:assembleDebug`.

`app/debug.keystore` es una clave de pruebas fija para poder actualizar sin desinstalar.
No sirve para publicar en tiendas.

## Qué incluye

- Partidas 4 contra 4 con bots: duelo por equipos (30 bajas) y captura de zonas (150 puntos).
- Correr (joystick a fondo), agacharse, deslizarse, saltar y apuntar.
- Fusil, subfusil, escopeta, francotirador, pistola y granadas. Disparo automático opcional.
- Ventajas, rachas (3 bajas: radar; 5 bajas: ataque aéreo), experiencia y desbloqueos guardados.
- Minimapa, registro de bajas, reaparición y sonidos sintetizados por código.

No incluye multijugador en línea.

## Código (`app/src/main/java/com/vertex/shooter`)

La lógica (`ai`, `combat`, `controls`, `core`, `levels`, `physics`, `player`, `systems`, `weapons`,
`audio/Synth`) no depende de Android. `engine`, `graphics`, `ui` y `audio/SoundEngine` sí.

## Verificación

`sh tests/run.sh` prueba la lógica, incluidas partidas completas entre bots.
