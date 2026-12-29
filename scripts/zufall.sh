#!/bin/bash
# Vergleich: Wie oft nimmt Folge 2 gleich die gewaehlte Quelle? Vorherige gegen neue Version, je 12 Starts.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M; S=http://10.0.2.2:8000
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
for v in alt2121 test alt2121 test; do
  adb uninstall $P > /dev/null; adb install /tmp/$v.apk; adb shell am start -n $P/.MainActivity > /dev/null; sleep 40; adb shell am force-stop $P; adb shell am start -n $P/.MainActivity > /dev/null; sleep 6; adb logcat -c
  adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$S/wahl" > /dev/null; wart "Folgen fertig: 5" 60; sleep 2; k DPAD_CENTER; wart "Test: |Inhalt: HLS 1280x720 Bild und Ton" 30; sleep 7; k DPAD_CENTER; wart "erstes Bild" 30; sleep 3; k DPAD_CENTER; wart "Quelle gewaehlt" 10; echo "$v: $(lg | grep -o 'gewaehlt: .*' | tail -1)" >> $O/result.txt; sleep 2
  g=0; s=0; t=0; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do adb logcat -c; k MEDIA_NEXT; wart "erstes Bild|Testseite" 30; sleep 4; e=$(lg | grep -o "Folgenquelle: S1 F2 .*" | head -1 | grep -oE "/w/[a-z]+"); l=$(lg | grep -o "Folgenquelle: S1 F2 .*" | tail -1 | grep -oE "/w/[a-z]+"); if lg | grep -q "Testseite wieder"; then t=$((t+1)); echo "$v $i Testseite ($e)" >> $O/einzeln.txt; { echo "== $v $i"; lg; } >> $O/protokoll.txt; break; fi; [ "$e" = /w/ganz ] && g=$((g+1)) || s=$((s+1)); echo "$v $i zuerst $e zuletzt $l" >> $O/einzeln.txt; k MEDIA_PREVIOUS; sleep 5; done
  echo "$v: sofort richtig $g, selbst korrigiert $s, Testseite $t" >> $O/result.txt
done
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
