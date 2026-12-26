#!/usr/bin/env bash
# Corre dentro del emulador que prende capturas.yml.
set -euo pipefail
APP="$(sed -n 's/.*applicationId = "\(.*\)".*/\1/p' app/build.gradle.kts)"
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

adb shell settings put global hide_error_dialogs 1 # los del emulador, cuando la máquina va lenta
# Barra de estado prolija: hora fija, batería llena y sin notificaciones.
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 1000
demo battery -e level 100 -e plugged false
demo notifications -e visible false

adb shell am instrument -w -e capturas si -e class ar.com.listadomestica.Capturas $APP.test/androidx.test.runner.AndroidJUnitRunner | tee salida.txt
grep -q "OK (1 test)" salida.txt
mkdir -p docs
for nombre in lista deslizar invitacion widget; do
  adb exec-out run-as $APP cat files/$nombre.png > $nombre.png
  convert $nombre.png -resize 480x -strip -colors 128 docs/$nombre.png
done
