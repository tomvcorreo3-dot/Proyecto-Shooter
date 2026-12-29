# Vértice: shooter 3D vertical para Android (primera entrega, v0.1)

Java + OpenGL ES 3.0, sin librerías externas ni editor visual. Mínimo Android 8.0 (API 26).

## Obtener el APK

**Opción A, sin instalar nada (GitHub):** crea un repositorio, sube el contenido de esta carpeta
(incluida `.github`), abre la pestaña *Actions* y descarga el artefacto `vertice-apk`.

**Opción B, Android Studio:** *Open* sobre esta carpeta, esperar la sincronización y pulsar *Run*.
Desde terminal, con el SDK de Android y JDK 17: `./gradlew :app:assembleDebug`.
El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Arquitectura (`app/src/main/java/com/vertex/shooter`)

| Módulo | Responsabilidad | Depende de Android |
|---|---|---|
| core | Ajustes, estado, entrada entre hilos | No |
| engine | Activity, bucle en el hilo GL, tiempo de GPU | Sí |
| graphics | Shaders, cubos instanciados, escena | Sí |
| physics | Cajas, rayos, colisiones, gravedad | No |
| player | Cámara y movimiento | No |
| weapons | Armas, munición, recarga | No |
| enemies | Cuerpo y vida del enemigo | No |
| ai | A* y máquina de estados | No |
| controls | Disposición y multitáctil | No |
| ui (el `/interface` pedido: esa palabra está reservada en Java) | HUD y menús | Sí |
| optimization | Perfiles, frustum culling, monitor | No |
| levels | Escenario | No |
| systems | Reglas de la partida, partículas, dificultad | No |

`audio` se creará en la fase 7.

Flujo: `HudView` (hilo de interfaz) escribe en `InputState` → `GameSurface` (hilo GL) llama a
`Game.update` y `SceneRenderer.draw` → publica una copia del estado al HUD a unos 30 Hz.

## Controles

Joystick en la mitad inferior izquierda; arrastrar en la zona derecha gira la cámara (también
arrastrando desde FUEGO). MIRA es un interruptor. ARMA alterna fusil y pistola.

## Qué incluye y qué falta

Incluido: movimiento, salto, cámara, apuntado, dos armas, recarga, un enemigo con patrulla,
persecución, ataque, cobertura y búsqueda, tres dificultades, puntuación, victoria y derrota,
menú, pausa, tres perfiles gráficos, partículas, niebla, frustum culling, pool de partículas,
LOD simple del enemigo y monitor de rendimiento.

Pendiente: oleadas y varios tipos de enemigo, sonido, selección de armas y partidas, sombras
reales (ahora son planas), materiales PBR, texturas, explosiones, modelos detallados (todo son
cajas), occlusion culling, carga progresiva y guardado de ajustes.

## Rendimiento: estado real

**No se ha medido en ningún dispositivo.** El monitor muestra datos medidos en el teléfono:

- FPS (media de 0,5 s) y media de los últimos 120 fotogramas.
- CPU: lógica y envío de comandos en el hilo GL (no es el uso total de CPU).
- GPU: solo si existe `GL_EXT_disjoint_timer_query`; si no, "no disponible".
- Memoria: heap Java y heap nativo (no es el consumo total del proceso).

## Verificación hecha

- `sh tests/run.sh`: 16 pruebas de la lógica, todas correctas.
- Shaders compilados y enlazados con WebGL2 (GLSL ES 3.00).
- Código Android comprobado con `javac` contra sustitutos mínimos de la API, **no** contra el
  SDK real.
- **APK no compilado ni probado**: el entorno de desarrollo no tenía SDK de Android.
