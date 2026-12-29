#!/bin/bash
# Kurzpruefung 2.12: startet die App, liest sie Ozet und Genel Izleyici?
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M; S=http://10.0.2.2:8000
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
mal(){ for i in $(seq $1); do adb shell input keyevent $2; sleep 0.3; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
pruef(){ if wart "$1" $2; then echo "OK $3" >> $O/result.txt; else echo "FEHLT: $3" >> $O/result.txt; lg | grep -v Messung | tail -6 >> $O/result.txt; fi; }
nicht(){ if lg | grep -qE -- "$1"; then echo "FEHLT: $2" >> $O/result.txt; lg | grep -E -- "$1" | tail -3 >> $O/result.txt; else echo "OK $2" >> $O/result.txt; fi; }
sichern(){ { echo "== $1"; lg; } >> $O/protokoll.txt; }
xml(){ adb shell uiautomator dump /sdcard/u.xml > /dev/null; adb shell cat /sdcard/u.xml; }
hat(){ xml > /tmp/h.xml; grep -qE "text=\"$1\"" /tmp/h.xml && echo "OK $2" >> $O/result.txt || { echo "FEHLT: $2" >> $O/result.txt; grep -oE 'text="[^"]+"' /tmp/h.xml | head -12 >> $O/result.txt; }; }
raus(){ for i in 1 2 3; do k BACK; sleep 1; xml | grep -q "Folgen aktualisieren" && return; done; }
send(){ adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$1" > /dev/null; }
probe(){ k DPAD_CENTER; wart "Inhalt: |Erste Medienquelle|laeuft in der Seite" 40; sleep 7; k DPAD_CENTER; wart "erstes Bild" 40; sleep 3; }
adb install -r /tmp/test.apk; adb shell am start -n $P/.MainActivity; sleep 45; adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 6
nah(){ w=$(lg | grep -oP "$1" | tail -1); if [ -n "$w" ] && [ $w -ge $2 ] && [ $w -le $3 ]; then echo "OK $4 ($w)" >> $O/result.txt; else echo "FEHLT: $4 ($w, soll $2 bis $3)" >> $O/result.txt; fi; }

an(){ k DPAD_RIGHT DPAD_CENTER DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_CENTER; sleep 1; shot $1; k DPAD_DOWN DPAD_DOWN DPAD_CENTER; pruef "vorspann ozet$" 5 "Haken gespeichert ($1)"; }
send $S/ozetserie; pruef "Folgen fertig: 2" 40 "App startet"; sleep 3; an 01_fenster; k DPAD_LEFT; probe; k DPAD_CENTER; wart "Quelle gewaehlt" 10; pruef "Schrift: Ozet" 20 "Ozet gelesen"; pruef "Intro-Knopf da" 15 "Knopf bei Ozet"; sleep 1; shot 02_ozet; k DPAD_CENTER; sleep 2; shot 03_sucht; pruef "Ozet uebersprungen: .* -> 7[3-7]" 60 "Ozet: Ende gefunden"; sleep 3; shot 04_danach; sichern ozet; raus; k BACK
send "https://www.kanald.com.tr/kucuk-aga/bolumler"; wart "vorbereitet" 150; sleep 2; an 05_kanald; adb logcat -c; k DPAD_DOWN DPAD_RIGHT DPAD_CENTER; pruef "erstes Bild" 60 "Kanal D startet"; pruef "Schrift: Hinweistafel" 8 "Genel Izleyici gelesen"; pruef "Intro-Knopf da" 3 "Knopf bei Genel Izleyici"; shot 06_genel; k DPAD_CENTER; sleep 3; shot 07_danach; sichern genel
adb logcat -d -b crash > $O/crash.txt; adb logcat -d | grep -iE "datatransport|TransportRuntime|MlKit|UnsatisfiedLink" | head -20 > $O/mlkit.txt; cat $O/result.txt; true
