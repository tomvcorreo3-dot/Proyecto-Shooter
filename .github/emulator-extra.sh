# Arranque en frío otra vez, ajustes y una partida de «Solo contra todos».
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/.engine.GameActivity >> "$OUT/arranque.txt"; sleep 15
shot 13-menu-otra-vez
menu 3 4; shot 14-ajustes
adb shell input keyevent BACK; sleep 3
menu 1; menu 1; shot 15-modo
menu 0 10; shot 16-otra-partida
tap "W-52*u" "H-32*u" 1; shot 17-granada-en-aire; sleep 1; shot 18-explosion
sleep 45; shot 19-combate
