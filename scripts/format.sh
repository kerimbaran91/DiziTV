#!/bin/bash
# Bildformat: 4:3-Video, feste Balken, Serie mit Merken, Webseiten-Player.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M; S=http://10.0.2.2:8000
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
pruef(){ if wart "$1" $2; then echo "OK $3" >> $O/result.txt; else echo "FEHLT: $3" >> $O/result.txt; lg | tail -6 >> $O/result.txt; fi; }
send(){ adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$S/$1" > /dev/null; }
nimm(){ wart "Inhalt: |Erste Medienquelle" 40; sleep 6; k DPAD_CENTER; wart "erstes Bild" 40; sleep 3; k DPAD_CENTER; wart "Quelle gewaehlt" 10; sleep 6; }
wahl(){ adb logcat -c; k DPAD_DOWN DPAD_DOWN; for i in 1 2 3 4 5 6 7; do k DPAD_RIGHT; done; [ -n "$3" ] && shot $3; k DPAD_CENTER; sleep 1; [ -n "$2" ] && shot $2; for i in $(seq $1); do k DPAD_DOWN; done; k DPAD_CENTER; sleep 7; }
adb install -r /tmp/test.apk; adb shell am start -n $P/.MainActivity; sleep 45; adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 6
send nur/vier.mp4; nimm; shot 01_vier_original; wahl 1 02_menue 02_knoepfe; pruef "Bildformat: Vollbild" 5 "Vollbild waehlbar"; shot 03_vier_vollbild; wahl 3; pruef "Bildformat: Strecken" 5 "Strecken waehlbar"; shot 04_vier_strecken; lg | grep -q "Seitenaufruf\|erstes Bild" && echo "FEHLT: Video neu geladen" >> $O/result.txt || echo "OK Umschalten ohne Neuladen" >> $O/result.txt; k BACK; sleep 1
send nur/balken.mp4; nimm; shot 05_balken_original; wahl 2; pruef "Bildformat: St.*rker" 5 "Staerker vergroessern waehlbar"; shot 06_balken_stark; k BACK; sleep 1
send wahl; wart "Folgen fertig: 5" 40; sleep 2; k DPAD_CENTER; wart "Inhalt: HLS 1280x720 Bild und Ton" 30; sleep 5; k DPAD_CENTER; wart "erstes Bild" 40; sleep 3; k DPAD_CENTER; wart "Quelle gewaehlt" 10; sleep 6; wahl 2; shot 07_serie_f1; adb logcat -c; k MEDIA_NEXT; pruef "erstes Bild" 40 "Naechste Folge spielt"; sleep 8; shot 08_serie_f2; k BACK BACK BACK
send bau/nurseite; wart "Folgen fertig: 2" 40; sleep 2; k DPAD_CENTER; sleep 12; k DPAD_CENTER; wart "erstes Bild" 40; sleep 2; k DPAD_CENTER; wart "Quelle gewaehlt" 10; sleep 6; shot 09_seite_original; wahl 2; pruef "Bildformat: St.*rker" 5 "Auch im Webseiten-Player waehlbar"; shot 10_seite_stark; k BACK BACK BACK
adb shell am force-stop $P; adb logcat -c; adb shell am start -n $P/.MainActivity > /dev/null; sleep 6; shot 11_start
xml(){ adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml; }
xml > /tmp/h.xml; grep -q 'text="Serien"' /tmp/h.xml && grep -q 'text="Videos"' /tmp/h.xml && ! grep -q 'text="Verlauf"' /tmp/h.xml && echo "OK Startseite ohne Verlauf" >> $O/result.txt || echo "FEHLT: Startseite ohne Verlauf" >> $O/result.txt
k DPAD_RIGHT DPAD_CENTER; sleep 3; shot 12_serie; xml | grep -q 'text="[^"]*Fortsetzen' && echo "OK Serie: Fortsetzen steht oben" >> $O/result.txt || echo "FEHLT: Serie: Fortsetzen" >> $O/result.txt
adb logcat -c; k DPAD_CENTER; pruef "erstes Bild" 40 "Serie: Fortsetzen spielt"; sleep 7; k BACK BACK; sleep 2; shot 13_zurueck; k DPAD_DOWN DPAD_CENTER; sleep 1; shot 14_video; xml | grep -q 'text="[^"]*Fortsetzen' && echo "OK Video: Fortsetzen im Menue" >> $O/result.txt || echo "FEHLT: Video: Fortsetzen" >> $O/result.txt; adb logcat -c; k DPAD_CENTER; pruef "erstes Bild" 40 "Video: Fortsetzen spielt"; sleep 3; shot 15_video_weiter
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
