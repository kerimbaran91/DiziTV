#!/bin/bash
# Kurzpruefung Ozet: Kavak Yelleri ab Folge 25, Ende im Hintergrund suchen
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

send "https://www.kanald.com.tr/kavakyelleri/bolumler"; pruef "vorbereitet" 200 "Serie geladen"; sleep 2; k DPAD_RIGHT DPAD_CENTER DPAD_DOWN DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_CENTER; pruef "scan vorspann ozet direkt$" 5 "Haken gespeichert"
adb logcat -c; k DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_DOWN DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT; shot 01_wahl; k DPAD_CENTER; pruef "Intro-Scan: S1 F" 20 "Folge startet"; wart "erstes Bild" 60; pruef "Ozet laeuft seit" 170 "Ozet gelesen"; pruef "Ozet-Suche: bis" 60 "Ende im Hintergrund gefunden"; pruef "automatisch uebersprungen: 1[4-9]....|automatisch uebersprungen: 2" 5 "Ein Sprung"; sleep 6; shot 02_nach_ozet; sleep 20; sichern erste
adb logcat -c; k MEDIA_NEXT; wart "erstes Bild" 60; pruef "Ozet-Suche: bis" 230 "Zweite Folge"; sleep 8; shot 03_zweite; sleep 15; sichern zweite
adb logcat -c; k MEDIA_NEXT; wart "erstes Bild" 60; pruef "Intro (voraus )?erkannt: " 40 "Dritte Folge: Intro"; pruef "Ozet-Suche ab .*erst nachsehen" 5 "Sucht schon vorher"; pruef "Ozet-Suche: bis" 60 "Dritte Folge: Ende gefunden"; sleep 8; shot 04_dritte; sichern dritte
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
