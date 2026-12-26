#!/bin/bash
# Touch-Gesten auf einem virtuellen Handy.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
chk(){ lg | grep -q -- "$1" && echo "OK $2" >> $O/result.txt || { echo "FEHLT: $2" >> $O/result.txt; lg | tail -4 >> $O/result.txt; }; }
waitfor(){ for i in $(seq $2); do lg | grep -q "$1" && return 0; sleep 1; done; echo "NICHT GESEHEN: $1" >> $O/result.txt; }
tipp(){ adb shell uiautomator dump /sdcard/u.xml > /dev/null; b=$(adb shell cat /sdcard/u.xml | grep -oP "text=\"$1[^\"]*\"[^>]*bounds=\"\K[^\"]+" | head -1); set -- $(echo $b | grep -oE "[0-9]+"); [ -n "$4" ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)) || echo "Knopf nicht gefunden: $1" >> $O/result.txt; sleep 2; }
sendung(){ adb shell input keyevent DPAD_DOWN; adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$1" > /dev/null; }
nimm(){ waitfor "Inhalt: " 40; sleep 3; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 40; sleep 2; adb shell input keyevent DPAD_CENTER; waitfor "Quelle gewaehlt" 10; sleep 1; }
gr(){ W=$(adb shell dumpsys window displays | grep -oP "cur=\K\d+x\d+" | head -1); }
mal(){ x=$((${W%x*}*$1/100)); y=$((${W#*x}*$2/100)); { echo "type= raw events"; echo "count= 1"; echo "speed= 1.0"; echo "start data >>"; for i in $(seq $3); do echo "Tap($x,$y,50)"; echo "UserWait(130)"; done; } > /tmp/tipp.txt; adb push /tmp/tipp.txt /data/local/tmp/tipp.txt > /dev/null; adb shell monkey -f /data/local/tmp/tipp.txt 1 >> $O/monkey.txt 2>&1; }
dreh(){ for i in 1 2 3 4; do gr; [ "$1" = quer ] && [ ${W%x*} -gt ${W#*x} ] && return; [ "$1" = hoch ] && [ ${W%x*} -lt ${W#*x} ] && return; adb emu rotate > /dev/null; sleep 4; done; echo "Drehen klappt nicht: $1 $W" >> $O/result.txt; }
adb install -r /tmp/test.apk; adb logcat -G 8M; adb shell settings put global window_animation_scale 0; adb shell settings put secure immersive_mode_confirmations confirmed; adb shell settings put global hide_error_dialogs 1; adb shell am force-stop com.google.android.apps.nexuslauncher; adb logcat -c
adb shell am start -n $P/.MainActivity; sleep 12; shot 01_start; gr; tipp x > /dev/null 2>&1; adb root > /dev/null; sleep 4; adb shell am force-stop $P; adb shell "sed -i 's#</map>#<boolean name=\"debug\" value=\"true\" /></map>#' /data/data/$P/shared_prefs/dizi.xml"
sendung "http://10.0.2.2:8000/nur/lang.mp4"; nimm; chk "Quelle gewaehlt" "Einzelnes Video getestet und gewaehlt"; dreh quer; sleep 7; shot 02_quer
for v in kalt warm warm2; do # erster Versuch nach frischem Start der App, einmal mit kaltem und danach mit warmem Testwerkzeug
  adb shell am force-stop $P; adb shell am start -n $P/.MainActivity > /dev/null; sleep 7; sendung "http://10.0.2.2:8000/nur/lang.mp4"; nimm; sleep 6; gr; adb logcat -c; mal 78 45 2; sleep 2; echo "Erster Doppeltipp $v ($W): $(lg | grep -oE "Tipp bei .*|Doppeltipp .*" | tr '\n' ' ')" >> $O/erster.txt
done
adb logcat -c; mal 78 45 2; sleep 2; chk "Doppeltipp +10 Sekunden" "Rechts doppelt = +10"
adb logcat -c; mal 78 45 4; shot 03_vor; sleep 2; chk "Doppeltipp +30 Sekunden" "Vier Tipps = +30"; lg | grep Doppel >> $O/gesten.txt
adb logcat -c; mal 20 45 2; shot 04_zurueck; sleep 2; chk "Doppeltipp .10 Sekunden" "Links doppelt = -10"; lg | grep Doppel >> $O/gesten.txt
adb logcat -c; mal 20 45 14; sleep 3; lg | grep Doppel >> $O/gesten.txt; chk "-> 0 ms" "Nicht vor den Anfang"
adb logcat -c; mal 78 45 18; lg | grep Doppel | tail -2 >> $O/gesten.txt; mal 20 45 9; sleep 6
adb logcat -c; mal 50 45 1; sleep 1.5; shot 05_einmal; lg | grep -q Doppel && echo "FEHLER: einfacher Tipp spult" >> $O/result.txt || echo "OK Einfacher Tipp spult nicht" >> $O/result.txt; mal 50 40 1; sleep 1.5; shot 06_nochmal
adb logcat -c; dreh hoch; sleep 2; shot 07_gedreht; echo "Bildschirm $W" >> $O/gesten.txt; mal 78 45 3; shot 08_hoch_vor; sleep 2; chk "Doppeltipp" "Doppeltipp im Hochformat"; mal 50 45 1; sleep 1; shot 09_hoch_knoepfe
lg | grep -q "ExoPlayer" && echo "FEHLER: Player neu geladen" >> $O/result.txt || echo "OK Drehen und Spulen ohne Neuladen" >> $O/result.txt; dreh quer
sendung "http://10.0.2.2:8000/nur/hls/live.m3u8"; nimm; sleep 5; mal 78 45 2; sleep 2; shot 10_live; lg | grep Doppel | tail -1 >> $O/gesten.txt
sendung "http://10.0.2.2:8000/bau/nurseite"; waitfor "Folgen fertig" 40; sleep 2; shot 11_serie; adb shell input keyevent DPAD_CENTER; sleep 12; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 40; sleep 2; adb shell input keyevent DPAD_CENTER; sleep 7; gr; shot 12_seite; chk "gewaehlt: Webseiten-Player" "Webseiten-Player gewaehlt"; mal 78 45 2; sleep 2; chk "Doppeltipp +" "Doppeltipp im Webseiten-Player"; shot 13_seite_vor; lg | grep Doppel >> $O/gesten.txt
sleep 3; adb shell input keyevent BACK; sleep 2; adb shell input keyevent BACK; sleep 2; shot 14_home; tipp Einstellungen; shot 15_einstellungen; tipp "Doppeltippen springt"; shot 16_intervall; tipp "30 Sekunden"; tipp "Debug-Modus"; shot 17_nachher; adb shell input keyevent BACK; sleep 1
adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 6; sendung "http://10.0.2.2:8000/nur/lang.mp4"; nimm; shot 18_debug; sleep 6; gr; mal 78 45 2; date +"Tipp gesendet %T" >> $O/gesten.txt; waitfor "Doppeltipp +30" 12; lg | grep "Doppeltipp" | tail -1 >> $O/gesten.txt; chk "Doppeltipp +30 Sekunden" "Intervall 30 gilt auch nach Neustart"
# Vorschlaege per Wischen
wisch(){ adb shell input swipe $((${W%x*}*$1/100)) $((${W#*x}*$2/100)) $((${W%x*}*$1/100)) $((${W#*x}*$3/100)) 180; sleep 2; }
sendung "http://10.0.2.2:8000/kat/film?id=1"; nimm; waitfor "Vorschlaege: " 40; sleep 7; gr; wisch 40 75 35; shot 20_wischen; chk "Vorschlaege offen" "Hochwischen zeigt Vorschlaege"; wisch 40 15 40; shot 21_zu; chk "Vorschlaege zu" "Runterwischen schliesst"
wisch 40 75 35; adb logcat -c; adb shell input tap $((${W%x*}*40/100)) $((${W#*x}*68/100)); waitfor "Kachel: " 5; waitfor "erstes Bild" 40; sleep 4; shot 22_gewaehlt; chk "Folgenquelle: .*haupt" "Vorschlag antippen spielt"; { echo "== wisch"; lg; } > $O/wisch.txt
adb logcat -d -b crash > $O/crash.txt; lg > $O/log.txt; cat $O/result.txt; true
