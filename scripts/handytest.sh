#!/bin/bash
# Touch-Gesten auf einem virtuellen Handy.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
chk(){ lg | grep -q -- "$1" && echo "OK $2" >> $O/result.txt || { echo "FEHLT: $2" >> $O/result.txt; lg | tail -4 >> $O/result.txt; }; }
waitfor(){ for i in $(seq $2); do lg | grep -q "$1" && return 0; sleep 1; done; echo "NICHT GESEHEN: $1" >> $O/result.txt; }
tipp(){ adb shell uiautomator dump /sdcard/u.xml > /dev/null; b=$(adb shell cat /sdcard/u.xml | grep -oP "text=\"$1[^\"]*\"[^>]*bounds=\"\K[^\"]+" | head -1); set -- $(echo $b | grep -oE "[0-9]+"); [ -n "$4" ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)) || echo "Knopf nicht gefunden: $1" >> $O/result.txt; sleep 2; }
mal(){ n=$3; c=""; for i in $(seq $n); do c="$c input tap $1 $2;"; done; adb shell "$c"; }
adb install -r /tmp/test.apk; adb logcat -G 8M; adb shell settings put global window_animation_scale 0; adb logcat -c
adb shell am start -n $P/.MainActivity; sleep 12; shot 01_start
adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "http://10.0.2.2:8000/nur/lang.mp4"; waitfor "erstes Bild" 40; chk "erstes Bild" "Einzelnes Video startet direkt"; sleep 8; shot 02_quer
adb logcat -c; mal 1900 500 2; sleep 0.2; shot 03_vor; sleep 2; chk "Doppeltipp +10 Sekunden" "Rechts doppelt = +10"
adb logcat -c; mal 1900 500 4; sleep 2; chk "Doppeltipp +30 Sekunden" "Vier Tipps = +30"; lg | grep Doppel >> $O/gesten.txt
adb logcat -c; mal 400 500 2; sleep 0.2; shot 04_zurueck; sleep 2; chk "Doppeltipp .10 Sekunden" "Links doppelt = -10"; lg | grep Doppel >> $O/gesten.txt
adb logcat -c; mal 400 500 14; sleep 3; lg | grep Doppel >> $O/gesten.txt; chk "-> 0 ms" "Nicht vor den Anfang"
adb logcat -c; mal 1900 500 25; sleep 3; lg | grep Doppel | tail -3 >> $O/gesten.txt; sleep 3; mal 400 500 6; sleep 2
adb logcat -c; adb shell input tap 1200 500; sleep 1.5; shot 05_einmal; lg | grep -q Doppel && echo "FEHLER: einfacher Tipp spult" >> $O/result.txt || echo "OK Einfacher Tipp spult nicht" >> $O/result.txt; adb shell input tap 1200 400; sleep 1.5; shot 06_nochmal
adb logcat -c; adb emu rotate; sleep 5; shot 07_gedreht; W=$(adb shell dumpsys window displays | grep -oP "cur=\K\d+x\d+" | head -1); echo "Bildschirm $W" >> $O/gesten.txt; mal $(( ${W%x*} * 3 / 4 )) 1100 2; sleep 0.2; shot 08_hoch_vor; sleep 2; chk "Doppeltipp" "Doppeltipp nach dem Drehen"; adb shell input tap 540 1000; sleep 1; shot 09_hoch_knoepfe
lg | grep -q "ExoPlayer" && echo "FEHLER: Player neu geladen" >> $O/result.txt || echo "OK Drehen und Spulen ohne Neuladen" >> $O/result.txt; for i in 1 2 3; do adb emu rotate; sleep 2; done
adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "http://10.0.2.2:8000/nur/hls/live.m3u8"; waitfor "erstes Bild" 40; sleep 5; mal 1900 500 2; sleep 2; shot 10_live; lg | grep Doppel | tail -1 >> $O/gesten.txt
adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "http://10.0.2.2:8000/bau/nurseite"; waitfor "Folgen fertig" 40; sleep 2; shot 11_serie; tipp ".*Abspielen"; waitfor "erstes Bild" 40; sleep 7; shot 12_seite; chk "Webseiten-Player" "Webseiten-Player uebernimmt"; mal 1900 500 2; sleep 2; chk "Doppeltipp +" "Doppeltipp im Webseiten-Player"; shot 13_seite_vor; lg | grep Doppel >> $O/gesten.txt
adb shell input keyevent BACK; sleep 2; adb shell input keyevent BACK; sleep 2; adb shell input keyevent BACK; sleep 2; shot 14_home; tipp Einstellungen; shot 15_einstellungen; tipp "Doppeltippen springt"; shot 16_intervall; tipp "30 Sekunden"; tipp "Debug-Modus"; shot 17_nachher; adb shell input keyevent BACK; sleep 1
adb shell am force-stop $P; adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "http://10.0.2.2:8000/nur/lang.mp4"; waitfor "erstes Bild" 40; shot 18_debug; sleep 6; mal 1900 500 2; sleep 2; chk "Doppeltipp +30 Sekunden" "Intervall 30 gilt auch nach Neustart"
adb logcat -d -b crash > $O/crash.txt; lg > $O/log.txt; cat $O/result.txt; true
