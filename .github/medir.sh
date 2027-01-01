#!/bin/bash
# Mide v0.5 y v0.6 en el mismo emulador con el monitor del propio juego.
mkdir -p medidas
PKG=com.vertex.shooter
adb shell wm size 720x1280
adb shell wm density 240
adb shell settings put secure immersive_mode_confirmations confirmed
W=1280; H=720
at() { python3 -c "
W,H=$W,$H; u=min(W/178,H/100)
print(int($1), int($2))"; }
tap() { timeout 60 adb shell input tap $(at "$1" "$2"); sleep "${3:-3}"; }
menu() { local col=$(( $1 % 2 )) row=$(( $1 / 2 )); local x="W/2-39.5*u"; [ $col = 1 ] && x="W/2+39.5*u"; tap "$x" "H*0.34+($row*15+6.25)*u" "${2:-3}"; }
for ronda in 1 2 3; do for g in bajo; do for v in v05 fin; do
  echo "$v $g $ronda"; adb uninstall $PKG >/dev/null 2>&1
  adb install -r $v.apk || exit 1
  adb shell am start -W -n $PKG/.engine.GameActivity > medidas/$v-$g-$ronda-arranque.txt; sleep 25
  menu 3; menu 6; if [ $g = bajo ]; then menu 1; menu 1; fi; timeout 60 adb exec-out screencap -p > medidas/$v-$g-$ronda-ajustes.png
  adb shell input keyevent BACK; sleep 3
  menu 0 20
  for n in 1 2; do timeout 60 adb exec-out screencap -p > medidas/$v-$g-$ronda-$n.png; sleep 12; done
  adb shell dumpsys meminfo $PKG | grep "TOTAL PSS" > medidas/$v-$g-$ronda-memoria.txt
done; done; done
