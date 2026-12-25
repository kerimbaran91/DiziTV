#!/bin/bash
# Bedient die App auf einem virtuellen Android TV nur mit Fernbedienungstasten.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv
shot(){ adb exec-out screencap -p > $O/$1.png; }
log(){ adb logcat -d -s DiziTV:* AndroidRuntime:E ActivityManager:E > $O/log.txt; }
waitfor(){ for i in $(seq $2); do adb logcat -d -s DiziTV:* | grep -q "$1" && return 0; sleep 1; done; echo "NICHT GESEHEN: $1" >> $O/result.txt; return 1; }
adb install -r /tmp/test.apk > $O/install.txt 2>&1
adb shell dumpsys package com.google.android.webview | grep -m1 versionName > $O/webview.txt; adb logcat -G 8M; adb logcat -c
adb shell am start -n $P/.MainActivity; sleep 8; shot 01_start
adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://www.kanald.com.tr/kucuk-aga/bolumler"; sleep 5; shot 02_suche
waitfor "vorbereitet" 150; shot 03_serie; log
adb logcat -c; adb shell input keyevent DPAD_CENTER; sleep 2; shot 04_laden
waitfor "erstes Bild" 60 && echo "OK Fortsetzen-Knopf (vorbereitet)" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log1.txt; sleep 8; shot 05_bild
adb shell input keyevent DPAD_CENTER; sleep 2; shot 06_pause; adb shell input keyevent DPAD_CENTER
for i in 1 2 3 4; do adb shell input keyevent DPAD_RIGHT; done; sleep 8; shot 07_gespult
adb shell input keyevent BACK; sleep 5; shot 08_zurueck
adb logcat -c; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_RIGHT; sleep 1; shot 09_folge2; adb shell input keyevent DPAD_CENTER
waitfor "erstes Bild" 120 && echo "OK Folge aus der Liste (kalt)" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log2.txt; sleep 12; shot 10_folge2_bild
adb shell input keyevent BACK; sleep 5; shot 11_fortsetzen
adb logcat -c; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 60 && echo "OK Fortsetzen (gemerkte Adresse)" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log3.txt; sleep 4; shot 12_weiter
adb logcat -c; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_RIGHT; adb shell input keyevent DPAD_RIGHT; sleep 1; shot 13_knopf; adb shell input keyevent DPAD_CENTER; sleep 2; shot 14_naechste_laedt
waitfor "erstes Bild" 120 && echo "OK Naechste Folge" >> $O/result.txt; adb logcat -d -s DiziTV:* > $O/log4.txt; sleep 10; shot 15_folge3
adb shell input keyevent BACK; sleep 3; adb shell input keyevent BACK; sleep 3; shot 16_home
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 1; done; }
# ---- Universeller Scanner ----
go(){ adb logcat -d -s DiziTV:* | grep -E "Werbeblocker:|Filterliste" >> $O/listen.txt; adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$1" > /dev/null; }
go "http://10.0.2.2:8000/"; sleep 25; shot 20_scanner; adb logcat -d -s DiziTV:* > $O/scan.txt
for w in "MP4 .*a.mp4" "WebM .*b.webm" "HLS .*api/strom" "DASH .*m.mpd" "DASH DRM .*drm.mpd" "Blob-Adresse" ".*versteckt" "403.*verboten"; do grep -q "Quelle.*$w" $O/scan.txt && echo "OK gefunden: $w" >> $O/result.txt || echo "FEHLT: $w" >> $O/result.txt; done
adb logcat -c; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 40 && echo "OK Quelle aus der Liste spielt" >> $O/result.txt; sleep 7; shot 21_scanner_spielt; adb shell input keyevent BACK; sleep 2; shot 22_scanner_zurueck
for i in 1 2 3 4 5 6 7 8 9; do adb shell input keyevent DPAD_DOWN; done; sleep 1; shot 23_scanner_unten; adb shell input keyevent --longpress DPAD_CENTER; sleep 2; shot 24_details; adb shell input keyevent BACK; adb shell input keyevent BACK; sleep 2; shot 25_home
for f in a.mp4 b.webm hls/master.m3u8 dash/m.mpd kurz.mp4 hls/live.m3u8; do go "http://10.0.2.2:8000/nur/$f"; sleep 9; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 40 && echo "OK spielt: $f" >> $O/result.txt; sleep 1; shot "30_$(echo $f | tr / _)"; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1; done
go "http://10.0.2.2:8000/nur/dash/drm.mpd"; sleep 9; shot 40_drm; go "http://10.0.2.2:8000/umleitung"; sleep 12; adb logcat -d -s DiziTV:* | grep -q "Quelle: .*versteckt" && echo "OK Weiterleitung auf andere Domain" >> $O/result.txt || echo "FEHLT: Weiterleitung" >> $O/result.txt
go "http://10.0.2.2:8000/klick"; sleep 8; shot 41_vor_klick; adb shell input keyevent DPAD_CENTER; sleep 3; adb shell input keyevent DPAD_LEFT; sleep 1; shot 42_zeiger; adb shell input keyevent DPAD_CENTER; sleep 4; adb shell input keyevent BACK; sleep 2; shot 43_nach_klick; adb logcat -d -s DiziTV:* | grep -q "Quelle: MP4.*kurz.mp4" && echo "OK Klick mit Zeiger laedt Video" >> $O/result.txt || echo "FEHLT: Klick mit Zeiger" >> $O/result.txt
chk(){ adb logcat -d -s DiziTV:* | grep -q "$1" && echo "OK $2" >> $O/result.txt || echo "FEHLT: $2" >> $O/result.txt; }
go "http://10.0.2.2:8000/werbung"; sleep 18; shot 50_werbung; chk "Werbung blockiert: https://googleads" "Werbeserver blockiert"; chk "blockiert: https://popads.net/weg" "Umleitung zu Werbung verhindert"; chk "Unsichtbare Werbeflaeche entfernt" "Unsichtbare Flaeche entfernt"
adb shell input keyevent DPAD_CENTER; sleep 3; adb shell input keyevent DPAD_CENTER; sleep 4; shot 51_klick; adb shell input keyevent BACK; sleep 2; shot 52_liste; chk "Quelle: MP4.*kurz.mp4" "Klick trifft das Video statt der Werbung"; adb logcat -d -s DiziTV:* > $O/werbung.txt
go "http://10.0.2.2:8000/fremd"; sleep 8; adb shell input keyevent DPAD_CENTER; sleep 3; adb shell input keyevent DPAD_CENTER; sleep 4; shot 53_nachfrage; chk "Nachfrage: https://example.com" "Nachfrage bei fremder Seite"; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_CENTER; sleep 6; shot 54_geoeffnet; adb shell input keyevent BACK; sleep 1
k DPAD_UP DPAD_UP DPAD_RIGHT DPAD_RIGHT; shot 55_schalter; k DPAD_CENTER; sleep 8; shot 56_aus
go "http://10.0.2.2:8000/werbung"; sleep 9; adb logcat -d -s DiziTV:* | grep -q "Werbung blockiert" && echo "FEHLER: blockiert trotz Aus" >> $O/result.txt || echo "OK Werbeblocker laesst sich ausschalten" >> $O/result.txt; k DPAD_UP DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_CENTER; sleep 5; shot 57_wieder_an
adb logcat -d | grep "Werbeblocker:" >> $O/werbung.txt
# ---- Folgenerkennung ----
nimm(){ waitfor "Inhalt: " 60; sleep 3; k DPAD_CENTER; waitfor "erstes Bild" 60; sleep 2; k DPAD_CENTER; waitfor "Quelle gewaehlt" 10 && echo "OK $1" >> $O/result.txt; adb logcat -d -s DiziTV:* >> $O/folgen.txt; sleep 1; }
nicht(){ adb logcat -d -s DiziTV:* | grep -q "$1" && echo "FEHLER: $2" >> $O/result.txt || echo "OK $2" >> $O/result.txt; }
fertig(){ waitfor "Folgen fertig: $1\$" $3 && echo "OK $2: $1 Folgen" >> $O/result.txt || { echo "FEHLT: $2: $1 Folgen" >> $O/result.txt; adb logcat -d -s DiziTV:* | tail -5 >> $O/result.txt; }; sleep 2; }
bild(){ waitfor "erstes Bild" 75 && echo "OK $1" >> $O/result.txt; adb logcat -d -s DiziTV:* >> $O/folgen.txt; sleep 2; }
S=http://10.0.2.2:8000
go "$S/serie"; sleep 7; shot 60_liest; fertig 45 "Karten, 2 Staffeln, Seiten" 90; shot 61_serie; adb logcat -d -s DiziTV:* >> $O/folgen.txt
adb logcat -c; k DPAD_CENTER; sleep 8; shot 62_testseite; nimm "Folge getestet und gewaehlt (iFrame im iFrame)"; shot 63_folge
adb logcat -c; k DPAD_DOWN; k DPAD_DOWN; shot 64_knoepfe; k DPAD_RIGHT DPAD_RIGHT DPAD_CENTER; bild "Naechste Folge"; chk "Folgenquelle: S1 F2" "Richtige Folge 2"
k BACK BACK; sleep 2; shot 65_zurueck; k DPAD_DOWN DPAD_LEFT DPAD_DOWN; shot 66_staffel2
go "$S/zahlen"; fertig 50 "Nur Zahlen" 60; shot 67_zahlen
go "$S/knoepfe"; fertig 6 "Knoepfe ohne Adresse" 60; shot 68_knoepfe; adb logcat -c; k DPAD_DOWN DPAD_RIGHT DPAD_CENTER; nimm "Knopf-Folge getestet"; chk "Test: .*n=2" "Knopf fuehrt zur richtigen Folge"; k BACK; sleep 2
go "$S/reiter"; fertig 9 "Staffelknoepfe" 60; shot 69_reiter; k DPAD_DOWN DPAD_LEFT DPAD_DOWN DPAD_CENTER; shot 70_reiter2; adb logcat -c; k DPAD_RIGHT DPAD_CENTER; nimm "Folge aus Staffel 2 getestet"; chk "Test: .*n=s2e2" "Richtige Staffel und Folge"; k BACK; sleep 2
go "$S/st1"; fertig 16 "Staffel 1 2 3 4 und Episoden (Links)" 60; shot 79_staffelzahlen
go "$S/st2"; fertig 16 "Staffel 1 2 3 4 und Episoden (Text davor)" 60
go "$S/st3"; fertig 16 "Staffel 1 2 3 4 und Episoden (Knoepfe)" 70
go "$S/st4"; fertig 16 "Staffeln untereinander mit Zahlen" 60
go "$S/st5"; fertig 19 "Staffelleiste ohne Beschriftung" 60
go "$S/start"; fertig 50 "Startseite fuehrt zur Uebersicht" 60
go "$S/bloecke"; fertig 10 "Staffelbloecke" 60
go "$S/unklar"; sleep 15; shot 71_unklar; nicht "Folgen einlesen" "Unklare Liste nicht automatisch"; k DPAD_DOWN DPAD_CENTER; fertig 4 "Auswahl von Hand" 30; shot 72_vonhand
go "$S/portal"; sleep 14; shot 73_portal; nicht "Folgen einlesen" "Portal nicht automatisch"
go "$S/blog"; sleep 14; shot 74_blog; nicht "Folgen einlesen" "Blog ohne Fehlalarm"
go "$S/drmfolge"; fertig 3 "Folgen ohne Video" 60; k DPAD_CENTER; sleep 16; shot 75_ohne_video; k BACK; sleep 2; shot 77_zurueck
go "$S/serie"; fertig 45 "Nochmal einlesen" 90; shot 78_nochmal
go "http://10.0.2.2:8000/gibtsnicht"; sleep 8; shot 44_404;
adb shell am start -n $P/.MainActivity -a android.intent.action.MAIN; adb shell input keyevent BACK; sleep 3; shot 46_home
adb logcat -d -b crash > $O/crash.txt; adb logcat -d | grep -E "ANR in|FATAL EXCEPTION" > $O/anr.txt
cat $O/result.txt
true
