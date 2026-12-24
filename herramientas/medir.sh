#!/usr/bin/env bash
# Mide dos APK de Omnibook con el mismo método y en el mismo emulador.
# Uso: medir.sh antes.apk ahora.apk  → medicion.csv (versión, medida, valor)
set -u
P=com.saerling.omnibook
A=$P/.MainActivity
OUT=medicion.csv
echo "version,medida,valor" > "$OUT"
anota() { echo "$1,$2,$3" | tee -a "$OUT"; }
# CPU gastada por la app y sus procesos de web, en centésimas de segundo.
cpu() {
  local t=0 v
  for pid in $(adb shell ps -A -o PID,NAME | tr -d '\r' | awk '/omnibook|webview_zygote|sandboxed_process/{print $1}'); do
    v=$(adb shell cat /proc/$pid/stat 2>/dev/null | tr -d '\r' | sed 's/.*) //' | awk '{print $12+$13}')
    t=$((t + ${v:-0}))
  done
  echo $t
}
mediana() { sort -n | awk '{a[NR]=$1} END{print a[int((NR+1)/2)]}'; }
pss() { adb shell dumpsys meminfo $P | tr -d '\r' | awk '/TOTAL PSS:/{print int($3/1024); exit}'; }

mide() {
  local v=$1 apk=$2
  adb logcat -c
  adb uninstall $P >/dev/null 2>&1
  adb install -r "$apk" >/dev/null || { anota "$v" instalar fallo; return; }
  anota "$v" apk_kb $(( $(stat -c %s "$apk") / 1024 ))
  adb shell am start -W -n $A >/dev/null; sleep 25; adb shell am force-stop $P
  adb shell cmd package compile -m speed-profile -f $P >/dev/null 2>&1
  for i in 1 2 3 4 5 6 7 8 9; do
    adb shell am force-stop $P; sleep 2
    adb shell am start -W -n $A | tr -d '\r' | awk '/TotalTime/{print $2}'
  done | tee /tmp/arranques | mediana > /tmp/m
  anota "$v" arranque_ms "$(cat /tmp/m)"
  # Volver a abrir la app: cuánta CPU gasta en sus primeros 40 segundos.
  adb shell am force-stop $P; sleep 3
  adb shell am start -W -n $A >/dev/null
  sleep 40; local c1; c1=$(cpu); anota "$v" cpu_abrir_40s_cs "$c1"
  anota "$v" memoria_mb "$(pss)"
  # Quieta en pantalla durante un minuto.
  sleep 20; adb shell dumpsys gfxinfo $P reset >/dev/null; c1=$(cpu); sleep 60; anota "$v" cpu_quieta_60s_cs $(( $(cpu) - c1 ))
  anota "$v" cuadros_quieta_60s "$(adb shell dumpsys gfxinfo $P | tr -d '\r' | awk -F': ' '/Total frames rendered/{print $2;exit}')"
  adb shell top -b -n1 -H -m 6 -o PID,%CPU,CMD | tail -6 | tr -s ' ' > "hilos-$v.txt"
  # En segundo plano durante un minuto.
  adb shell input keyevent KEYCODE_HOME; sleep 5; c1=$(cpu); sleep 60
  anota "$v" cpu_segundo_plano_60s_cs $(( $(cpu) - c1 ))
  # Desplazar 20 veces: cuadros lentos.
  adb shell am start -W -n $A >/dev/null; sleep 5
  local w h; read -r w h < <(adb shell wm size | tr -d '\r' | sed -n 's/.*: \([0-9]*\)x\([0-9]*\)/\1 \2/p' | tail -1)
  adb shell dumpsys gfxinfo $P reset >/dev/null
  for i in 1 2 3 4 5 6 7 8 9 10; do
    adb shell input swipe $((w/2)) $((h*2/3)) $((w/2)) $((h/3)) 250; sleep 0.6
    adb shell input swipe $((w/2)) $((h/3)) $((w/2)) $((h*2/3)) 250; sleep 0.6
  done
  adb shell dumpsys gfxinfo $P | tr -d '\r' > /tmp/gfx
  anota "$v" cuadros "$(awk -F': ' '/Total frames rendered/{print $2;exit}' /tmp/gfx)"
  anota "$v" cuadro_p90_ms "$(awk '/90th percentile/{gsub("ms","",$3);print $3;exit}' /tmp/gfx)"
  adb exec-out screencap -p > "pantalla-$v.png"
  adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
  adb shell cat /sdcard/v.xml | grep -o 'text="[^"]\+"' | sed 's/text=//' | paste -sd ' ' - > "textos-$v.txt"
  adb logcat -d -s AndroidRuntime:E | tail -30 > "fallos-$v.txt"
}
adb shell settings put global window_animation_scale 1
mide antes "$1"
mide ahora "$2"
mide antes2 "$1"
mide ahora2 "$2"
cat "$OUT"
