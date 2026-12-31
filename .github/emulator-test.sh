#!/bin/bash
# Instala la APK de publicación en un Android emulado, juega con toques y guarda capturas y registro.
OUT=emulador
PKG=com.vertex.shooter
mkdir -p "$OUT"
adb shell wm size 720x1280
adb shell wm density 240
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -G 8M
adb logcat -c
adb install -r vertice.apk || exit 1
adb shell am start -W -n $PKG/.engine.GameActivity | tee "$OUT/arranque.txt"
sleep 30
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
shot 01-menu
read W H < <(python3 -c "import struct;d=open('$OUT/01-menu.png','rb').read(24);print(*struct.unpack('>II',d[16:24]))")
echo "pantalla ${W}x${H}" >> "$OUT/arranque.txt"
# Coordenadas en las mismas unidades que controls/HudLayout.
at() { python3 -c "
W,H=$W,$H; u=min(W/178,H/100)
print(int(eval('$1')), int(eval('$2')))"; }
tap() { adb shell input tap $(at "$1" "$2"); sleep "${3:-3}"; }
hold() { p=$(at "$1" "$2"); adb shell input swipe $p $p "$3"; }
menu() { local col=$(( $1 % 2 )) row=$(( $1 / 2 )); local x="W/2-39.5*u"; [ $col = 1 ] && x="W/2+39.5*u"; tap "$x" "H*0.34+($row*15+6.25)*u" "${2:-3}"; }

menu 2 5; shot 02-equipamiento
adb shell input keyevent BACK; sleep 3
menu 0 12; shot 03-partida
hold "W-28*u" "H-30*u" 2500 & sleep 1.2; shot 04-disparo; wait
tap "W-49*u" "H-13*u" 1; shot 05-recarga; sleep 3
# Caminar hacia delante mientras se dispara.
S=$(at "26*u" "H-26*u"); T=$(at "26*u" "H-44*u")
adb shell input swipe $S $T 4000 & sleep 3; shot 06-caminando; wait
tap "W-52*u" "H-32*u" 4; shot 07-granada
tap "W-11*u" "H-47*u" 2; shot 08-apuntando; tap "W-11*u" "H-47*u" 1
sleep 25; shot 09-combate
tap "W-9*u" "9*u" 3; shot 10-pausa
menu 0 3
# Salir y volver: ciclo de vida de Android.
adb shell input keyevent HOME; sleep 5
adb shell am start -n $PKG/.engine.GameActivity; sleep 12; shot 11-al-volver
adb shell dumpsys meminfo $PKG > "$OUT/memoria.txt"
# Toques y arrastres aleatorios solo dentro del juego.
adb shell monkey -p $PKG --throttle 60 --pct-touch 60 --pct-motion 40 -s 7 1500 > "$OUT/monkey.txt" 2>&1
sleep 5; shot 12-tras-monkey
EXTRA=".github/emulator-extra.sh"
[ -f "$EXTRA" ] && . "$EXTRA"
ALIVE=$(adb shell pidof $PKG | tr -d '\r')
adb logcat -d > "$OUT/logcat-completo.txt"
grep -E "FATAL|AndroidRuntime|$PKG|ANR in|libEGL|GLES|Shader|Enlace" "$OUT/logcat-completo.txt" | head -400 > "$OUT/logcat.txt"
rm "$OUT/logcat-completo.txt"
if grep -qE "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat.txt"; then echo "FALLO: cierre o bloqueo" | tee -a "$OUT/arranque.txt"; exit 1; fi
if [ -z "$ALIVE" ]; then echo "FALLO: la aplicación no sigue abierta" | tee -a "$OUT/arranque.txt"; exit 1; fi
echo "OK: sin cierres ni bloqueos" | tee -a "$OUT/arranque.txt"
