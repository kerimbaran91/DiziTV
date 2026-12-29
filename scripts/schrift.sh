#!/bin/bash
# Kurzpruefung Sponsor: Kavak Yelleri, Folge 2 und 3 lernen, Folge 4 alles zusammen ueberspringen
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

send "https://www.kanald.com.tr/kavakyelleri/bolumler"; pruef "vorbereitet" 200 "Serie geladen"; sleep 2; k DPAD_RIGHT DPAD_CENTER; sleep 1; shot 01_fenster; k DPAD_DOWN DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_CENTER DPAD_DOWN DPAD_DOWN DPAD_CENTER; sleep 1; shot 02_haken; k DPAD_DOWN DPAD_CENTER; pruef "scan vorspann direkt$" 5 "Haken gespeichert"
adb logcat -c; k DPAD_DOWN DPAD_RIGHT DPAD_CENTER; pruef "Intro-Scan: S1 F2" 20 "Folge 2"; wart "erstes Bild" 60; sleep 165; k MEDIA_NEXT; pruef "Intro-Scan: S1 F3" 10 "Folge 3"; pruef "gemerkt, 1 Folgen" 10 "Folge 2 gemerkt"; wart "F3" 1; sleep 170; k MEDIA_NEXT; pruef "Intro gelernt" 30 "Intro gelernt"; pruef "Sponsor gelernt" 5 "Tims gelernt"; pruef "Sponsor erkannt" 60 "Tims in Folge 4 erkannt"; pruef "automatisch uebersprungen" 30 "Springt von selbst"; sleep 12; shot 03_folge4; sichern folge4; raus; k DPAD_RIGHT DPAD_CENTER; sleep 1; shot 04_stand; hat "Sponsor erkannt, 0:0[3-6] lang." "Stand im Fenster"; k BACK
k DPAD_LEFT; k DPAD_DOWN DPAD_CENTER; adb logcat -c; wart "erstes Bild" 40; k MEDIA_PREVIOUS; sleep 8; k MEDIA_PREVIOUS; sleep 8; k MEDIA_PREVIOUS; wart "S1 F1" 20; sleep 45; shot 05_folge1; sichern folge1
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
