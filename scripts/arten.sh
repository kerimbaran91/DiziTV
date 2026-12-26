#!/bin/bash
# Jede Playerart aus dem Katalog oeffnen: startet das Video?
adb(){ timeout 25 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
timeout 200 "$(which adb)" install -r /tmp/test.apk; adb shell am start -n $P/.MainActivity; sleep 40
kat(){ adb shell am force-stop $P; adb shell pm clear $P > /dev/null; adb shell am start -n $P/.MainActivity > /dev/null; sleep 5; k DPAD_UP; adb shell input text "$(echo "$1" | sed 's/&/\\&/g')"; sleep 1; adb shell input keyevent BACK; sleep 1; k DPAD_DOWN DPAD_DOWN DPAD_DOWN; adb logcat -c; k DPAD_CENTER; }
if [ "$1" = echt ]; then L=$(cat scripts/echt.txt); else L="vielemp4 wortvorschau stumm zweiklick kleinplayer galerie folgen spaeterplayer hlsvorschau altersfrage postermp4 sofort nach10s echteklick unbekannt langsam worker mime schatten vorspann hintergrund nurseite origin einmal stummklick referer"; fi
n=0
for t in $L; do n=$((n+1)); [ $SECONDS -gt 1900 ] && { echo "ZEIT VORBEI ab $t" >> $O/result.txt; break; }; if [ "$1" = echt ]; then kat "$t"; b=$(printf %02d $n); else kat "http://10.0.2.2:8000/kat/artliste?k=$t"; b=$t; fi
  if ! wart "erste Kacheln" 30; then echo "KEINE KACHELN $t" >> $O/result.txt; shot ${b}_leer; { echo "== $t"; lg; } >> $O/protokoll.txt; continue; fi
  sleep 5; shot ${b}_1katalog; k DPAD_CENTER; s=$(date +%s); if wart "erstes Bild|Folge ohne Video|Kachel ist eine|Testseite wieder" 62 && lg | grep -qE "erstes Bild|Kachel ist eine Uebersicht"; then r="OK    $t nach $(( $(date +%s) - s )) s: $(lg | grep -oE "Folgenquelle: .*|Webseiten-Player: .*|Kachel ist eine Uebersicht" | tail -1 | cut -c1-120)"; else r="NICHT $t: $(lg | grep -oE "Folge ohne Video.*|Kachel ist eine Serie.*|Player-Fehler.*" | tail -1)"; fi
  sleep 9; shot ${b}_2video; echo "$r | $(lg | grep -oE "Vorschlaege: [0-9]+" | tail -1)" >> $O/result.txt; k DPAD_DOWN DPAD_DOWN; sleep 6; shot ${b}_3vorschlaege; { echo "== $t"; lg; } >> $O/protokoll.txt
done
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
