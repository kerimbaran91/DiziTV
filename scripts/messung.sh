#!/bin/bash
# Dieselben Folgen mit Version 1.7 und der neuen Version starten und die Zeit bis zum ersten Bild vergleichen.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv
curl -sfL -o /tmp/alt.apk https://github.com/kerimbaran91/DiziTV/releases/download/v8/DiziTV_v1.7.apk
adb logcat -G 8M
for v in alt neu; do
  adb uninstall $P > /dev/null 2>&1; [ $v = alt ] && adb install -r /tmp/alt.apk || adb install -r /tmp/test.apk; adb logcat -c; adb shell am start -n $P/.MainActivity; sleep 25
  for k in sofort nach10s zweiklick echteklick unbekannt langsam worker mime schatten vorspann hintergrund nurseite origin; do
    adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "http://10.0.2.2:8000/bau/$k" > /dev/null
    for i in $(seq 30); do adb logcat -d -s DiziTV:* | grep -q "Folgen fertig: 2$" && break; sleep 1; done; sleep 2; adb logcat -c; adb shell input keyevent DPAD_CENTER
    r="kein Video"; for i in $(seq 55); do L=$(adb logcat -d -s DiziTV:*); m=$(echo "$L" | grep -oP "erstes Bild nach \K\d+" | tail -1); [ -n "$m" ] && { r="$m"; break; }; echo "$L" | grep -q "Folge ohne Video" && break; sleep 1; done
    sleep 1; w=$(adb logcat -d -s DiziTV:* | grep -oE "(Folgenquelle|Webseiten-Player): .*" | tail -1 | grep -oE "[^/]*$"); echo "$v;$k;$r;$w" >> $O/result.txt; { echo "== $v $k"; adb logcat -d -s DiziTV:* AndroidRuntime:E; } >> $O/protokoll.txt
    adb exec-out screencap -p > $O/${v}_$k.png; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1
  done
done
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
