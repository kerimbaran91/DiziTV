#!/bin/bash
# Testseite: Quelle waehlen, Wahl fuer die naechsten Folgen, Rueckkehr zur Testseite.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 1; done; }
ok(){ echo "OK $1" >> $O/result.txt; }; weg(){ echo "FEHLT: $1" >> $O/result.txt; lg | tail -5 >> $O/result.txt; }
wart(){ for i in $(seq $2); do lg | grep -qE "$1" && return 0; sleep 1; done; return 1; }
pruef(){ wart "$1" $2 && ok "$3" || weg "$3"; }
sichern(){ { echo "== $1"; lg; } >> $O/protokoll.txt; }
go(){ adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "http://10.0.2.2:8000/$1" > /dev/null; }
adb install -r /tmp/test.apk; ("$(which adb)" logcat -v time -s DiziTV:* AndroidRuntime:E lowmemorykiller:* ActivityManager:I >> $O/alles.txt &); adb shell am start -n $P/.MainActivity; sleep 45; adb shell am start -n $P/.MainActivity; sleep 5
go wahl; pruef "Folgen fertig: 5$" 40 "Wahlserie eingelesen"; sleep 2; adb logcat -c; k DPAD_CENTER; for i in 1 2 3 4 5 6 7 8 9 10 11 12; do [ $(lg | grep -c "Inhalt:") -ge 4 ] && break; sleep 1; done; sleep 2; shot 01_testseite; lg | grep Inhalt >> $O/inhalt.txt
k DPAD_CENTER; pruef "erstes Bild" 40 "Probe spielt"; pruef "Test: HLS\|1280x720\|3 .*ganz" 1 "Oben steht 720p mit Bild und Ton"; sleep 3; shot 02_probe
k DPAD_RIGHT DPAD_CENTER; sleep 6; shot 03_naechste; k BACK; sleep 2; shot 04_liste; adb logcat -c; k DPAD_UP DPAD_UP DPAD_UP DPAD_UP DPAD_DOWN DPAD_CENTER; wart "erstes Bild" 30; sleep 2; k DPAD_CENTER; pruef "gewaehlt: HLS\|1280x720\|3" 10 "Diese nehmen merkt HLS 1280x720"; sleep 2; shot 05_genommen; sichern wahl1
adb logcat -c; k MEDIA_NEXT; pruef "erstes Bild" 40 "Folge 2 startet von selbst"; pruef "Folgenquelle: S1 F2 .*ganz" 1 "Folge 2 nimmt HLS 1280x720"; shot 06_folge2; sichern wahl2
adb logcat -c; k MEDIA_NEXT; pruef "Testseite wieder" 40 "Folge 3 ohne 720p: Testseite"; sleep 6; shot 07_testseite3; k DPAD_CENTER; wart "erstes Bild" 30; sleep 2; shot 08_probe3; k DPAD_CENTER; pruef "gewaehlt: HLS\|640x360\|3" 10 "Neue Wahl 640x360"; sichern wahl3
adb logcat -c; k MEDIA_NEXT; pruef "Testseite wieder" 40 "Folge 4 lehnt ab: Testseite"; sleep 5; shot 09_testseite4; sichern wahl4; k BACK; sleep 2; shot 10_serie
adb logcat -c; k DPAD_DOWN DPAD_DOWN DPAD_RIGHT; shot 11_folge5; k DPAD_CENTER; pruef "Testseite wieder.*nur Bild|Testseite wieder.*nicht" 30 "Folge 5 nur Bild: Testseite"; sleep 4; shot 12_testseite5; sichern wahl5; k BACK; sleep 2
go paar; wart "Folgen fertig: 5$" 40; sleep 2; adb logcat -c; k DPAD_CENTER; sleep 10; shot 13_paar; k DPAD_CENTER; wart "erstes Bild" 40; sleep 3; shot 14_paar_probe; k DPAD_CENTER; pruef "gewaehlt: HLS \+ Ton\|1280x720\|3" 10 "Bild und Ton zusammengesetzt"; adb logcat -c; k MEDIA_NEXT; pruef "erstes Bild" 40 "Zusammengesetzte Quelle bei Folge 2"; sleep 2; shot 15_paar_folge2; sichern paar
for t in sofort zweiklick echteklick unbekannt langsam worker mime schatten vorspann hintergrund origin referer nurseite einmal stumm werbungdann; do
  go bau/$t; wart "Folgen fertig: 2$" 40; sleep 2; adb logcat -c; k DPAD_CENTER; wart "Inhalt:|Erste Medienquelle|laeuft in der Seite" 40; sleep 7; [ $t = werbungdann ] && sleep 9; k DPAD_CENTER
  for n in 1 2 3 4; do echo "--- $t Versuch $n $(adb shell date +%T)" >> $O/alles.txt; [ $n = 1 ] || shot 21_${t}_$n; wart "erstes Bild|Test fehlgeschlagen" 45; lg | grep -q "erstes Bild" && break; adb logcat -c; sleep 1; k DPAD_CENTER; done; sleep 2; shot 20_$t; k DPAD_CENTER; wart "Quelle gewaehlt" 8; w=$(lg | grep -oE "gewaehlt: .*" | tail -1); sichern $t
  adb logcat -c; k MEDIA_NEXT; if wart "erstes Bild|Testseite wieder" 60 && lg | grep -q "erstes Bild"; then ok "$t: $w, Folge 2 von selbst nach $(lg | grep -oP "erstes Bild nach \K\d+" | tail -1) ms"; else weg "$t: $w, Folge 2"; fi; sichern $t-2; k BACK; k BACK; k BACK
done
adb logcat -d -b crash > $O/crash.txt; adb logcat -d -b events | grep -iE "am_kill|am_proc_died|am_crash|am_anr" | grep dizitv > $O/ende.txt; cat $O/result.txt; true
