#!/bin/bash
# Intro-Fenster und Knopf mit dem Finger.
eval "$(sed -n '3,14p' scripts/handytest.sh)"
halt(){ adb shell input swipe $1 $2 $1 $2 $3; sleep 1; }
mitte(){ adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml | grep -oP "text=\"\K$1\"[^>]*bounds=\"[^\"]+" | sed -n ${2:-1}p | grep -oE "\[.*" | grep -oE "[0-9]+" | tr '\n' ' ' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'; }
adb install -r /tmp/test.apk; adb logcat -G 8M; adb shell settings put secure immersive_mode_confirmations confirmed; adb shell settings put global hide_error_dialogs 1; adb shell am force-stop com.google.android.apps.nexuslauncher
adb shell am start -n $P/.MainActivity; sleep 25; tipp x > /dev/null 2>&1; adb shell am start -n $P/.MainActivity; sleep 5; sendung "http://10.0.2.2:8000/bau/sofort"; waitfor "Folgen fertig: 2" 40; sleep 3; gr; echo "$W" >> $O/gesten.txt; shot 01_serie; tipp "Intro"; shot 02_fenster
m="$(mitte '\+' 1)"; s="$(mitte '−' 2)"; echo "plus $m, minus $s" >> $O/gesten.txt; adb shell input tap $m; sleep 1; adb shell input tap $m; sleep 1; adb shell input tap $(mitte '−' 1); sleep 1; halt $s 1900; shot 03_gehalten; tipp "Speichern"; lg | grep "Intro .*: " >> $O/gesten.txt; chk "Intro Sofort: [6-9]\\|Intro sofort: [6-9]\\|Intro .*: 1[01][0-9]000" "Mit dem Finger eingestellt"
nimm2(){ tipp "▶"; waitfor "Inhalt: " 40; sleep 5; shot 03b_liste; tipp "MP4"; waitfor "erstes Bild" 40; waitfor "Quelle gewaehlt" 35; sleep 2; }
nimm2; adb logcat -c; adb shell input keyevent MEDIA_NEXT; waitfor "Intro-Knopf da" 40; sleep 7; gr; shot 04_knopf; if [ ${W%x*} -lt ${W#*x} ]; then adb shell input tap $((${W%x*}*68/100)) $((${W#*x}*93/100)); else adb shell input tap $((${W%x*}*88/100)) $((${W#*x}*86/100)); fi; sleep 2; shot 05_danach; chk "Intro uebersprungen" "Antippen springt"
sleep 1; adb logcat -c; mal 78 40 2; sleep 2; chk "Doppeltipp" "Doppeltippen geht neben dem Knopf"; shot 06_doppelt
adb logcat -d -b crash > $O/crash.txt; lg > $O/log.txt; cat $O/result.txt; true
