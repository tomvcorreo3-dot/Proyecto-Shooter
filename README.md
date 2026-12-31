# Vértice: shooter 3D horizontal para Android (v0.5)

Java + OpenGL ES 3.0, sin librerías externas ni editor visual. Mínimo Android 8.0 (API 26).

## Obtener el APK

Cada cambio en `main` publica `vertice.apk` en *Releases*. Para compilar en un PC (SDK de Android,
JDK 17 y Gradle 8.9): `gradle :app:assembleRelease`.

`app/debug.keystore` es una clave de pruebas fija para poder actualizar sin desinstalar.
No sirve para publicar en tiendas.

## Qué incluye

- Partidas 4 contra 4 con bots: duelo por equipos (30 bajas) y captura de zonas (150 puntos).
- Modo «Solo contra todos»: los 8 combatientes son rivales; gana quien llega a 15 bajas.
- Correr (joystick a fondo), agacharse, deslizarse, saltar y apuntar.
- Fusil, subfusil, escopeta, francotirador, pistola y granadas. Disparo automático opcional.
- Ventajas, rachas (3 bajas: radar; 5 bajas: ataque aéreo), experiencia y desbloqueos guardados.
- Minimapa, registro de bajas, reaparición y sonidos sintetizados por código.
- Arma especial «Alas de Libertad»: proyectil de energía con daño en área y sonidos propios.
- Texturas, cielo, sombras, soldados articulados, armas en primera persona y menús, todo generado por código.

No incluye multijugador en línea.

## Código (`app/src/main/java/com/vertex/shooter`)

La lógica (`ai`, `combat`, `controls`, `core`, `levels`, `physics`, `player`, `systems`, `weapons`,
`audio/Synth`) no depende de Android; tampoco los modelos, las texturas, la composición de la escena
(`graphics`) ni el dibujo del HUD (`ui/HudRenderer`). Solo dependen de Android `engine`,
`graphics/SceneRenderer`, `ui/HudView` y `audio/SoundEngine`.

## El modelo del arma especial

`app/src/main/assets/wings.bin` se convirtió de un modelo GLB aportado por el autor del proyecto.
Su diseño se parece a la Ray Gun de *Call of Duty* (Activision): antes de distribuir el juego,
conviene sustituirlo por un diseño propio.

## Verificación

`sh tests/run.sh` prueba la lógica, incluidas partidas completas entre bots.
