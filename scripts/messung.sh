#!/bin/bash
# Dieselben Folgen mit Version 1.8 und der neuen Version starten und die Zeit bis zum ersten Bild vergleichen.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv
curl -sfL -o /tmp/alt.apk https://github.com/kerimbaran91/DiziTV/releases/download/v9/DiziTV_v1.8.apk
adb logcat -G 8M
messen(){ # Version, Name: Zeit bis zum ersten Bild
  T=$(date +%s%N); r="kein Bild"; for i in $(seq 80); do L=$(adb logcat -d -s DiziTV:*); m=$(echo "$L" | grep -oP "erstes Bild nach \K\d+" | tail -1); [ -n "$m" ] && { r="$m"; break; }; echo "$L" | grep -q "Folge ohne Video" && break; sleep 1; done; g=$((($(date +%s%N)-T)/1000000))
  sleep 1; w=$(adb logcat -d -s DiziTV:* | grep -oE "(Folgenquelle|Webseiten-Player): .*" | tail -1 | grep -oE "[^/]*$"); echo "$1;$2;$r;Uhr $g;$w" >> $O/result.txt; { echo "== $1 $2"; adb logcat -d -s DiziTV:* AndroidRuntime:E; } >> $O/protokoll.txt; adb exec-out screencap -p > "$O/${1}_${2/:/_}.png"
}
for v in alt neu; do
  adb uninstall $P > /dev/null 2>&1; [ $v = alt ] && adb install -r /tmp/alt.apk || adb install -r /tmp/test.apk; adb logcat -c; adb shell am start -n $P/.MainActivity; sleep 25
  for k in sofort nach10s zweiklick echteklick unbekannt langsam worker mime schatten vorspann hintergrund nurseite origin tropf referer werbungdann einmal stumm stummklick direkt:einmal direkt:stumm; do
    adb logcat -c; [ "${k%%:*}" = direkt ] && U="http://10.0.2.2:8001/baup/${k#*:}" || U="http://10.0.2.2:8000/bau/$k"
    adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$U" > /dev/null
    if [ "${k%%:*}" = direkt ]; then messen $v $k; else for i in $(seq 30); do adb logcat -d -s DiziTV:* | grep -q "Folgen fertig: 2$" && break; sleep 1; done; sleep 2; adb logcat -c; adb shell input keyevent DPAD_CENTER; messen $v $k; fi
    case $k in einmal|stumm) sleep 5; adb shell input keyevent BACK; sleep 2; adb logcat -c; for x in DPAD_DOWN DPAD_RIGHT DPAD_CENTER; do adb shell input keyevent $x; sleep 0.5; done; messen $v $k-Folge2;; esac
    adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1
  done
done
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
