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
# ---- Universeller Scanner ----
go(){ adb logcat -d -s DiziTV:* | grep -E "Werbeblocker:|Filterliste" >> $O/listen.txt; adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$1" > /dev/null; }
go "http://10.0.2.2:8000/"; sleep 25; shot 20_scanner; adb logcat -d -s DiziTV:* > $O/scan.txt
for w in "MP4 .*a.mp4" "WebM .*b.webm" "HLS .*api/strom" "DASH .*m.mpd" "DASH DRM .*drm.mpd" "Blob-Adresse" "MP4 .*versteckt" "403.*verboten"; do grep -q "Quelle.*$w" $O/scan.txt && echo "OK gefunden: $w" >> $O/result.txt || echo "FEHLT: $w" >> $O/result.txt; done
adb logcat -c; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 40 && echo "OK Quelle aus der Liste spielt" >> $O/result.txt; sleep 7; shot 21_scanner_spielt; adb shell input keyevent BACK; sleep 2; shot 22_scanner_zurueck
for i in 1 2 3 4 5 6 7 8 9; do adb shell input keyevent DPAD_DOWN; done; sleep 1; shot 23_scanner_unten; adb shell input keyevent --longpress DPAD_CENTER; sleep 2; shot 24_details; adb shell input keyevent BACK; adb shell input keyevent BACK; sleep 2; shot 25_home
for f in a.mp4 b.webm hls/master.m3u8 dash/m.mpd kurz.mp4 hls/live.m3u8; do go "http://10.0.2.2:8000/nur/$f"; sleep 9; adb shell input keyevent DPAD_CENTER; waitfor "erstes Bild" 40 && echo "OK spielt: $f" >> $O/result.txt; sleep 1; shot "30_$(echo $f | tr / _)"; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1; done
go "http://10.0.2.2:8000/nur/dash/drm.mpd"; sleep 9; shot 40_drm; go "http://10.0.2.2:8000/umleitung"; sleep 12; adb logcat -d -s DiziTV:* | grep -q "Quelle: MP4.*versteckt" && echo "OK Weiterleitung auf andere Domain" >> $O/result.txt || echo "FEHLT: Weiterleitung" >> $O/result.txt
go "http://10.0.2.2:8000/klick"; sleep 8; shot 41_vor_klick; adb shell input keyevent DPAD_CENTER; sleep 3; adb shell input keyevent DPAD_LEFT; sleep 1; shot 42_zeiger; adb shell input keyevent DPAD_CENTER; sleep 4; adb shell input keyevent BACK; sleep 2; shot 43_nach_klick; adb logcat -d -s DiziTV:* | grep -q "Quelle: MP4.*kurz.mp4" && echo "OK Klick mit Zeiger laedt Video" >> $O/result.txt || echo "FEHLT: Klick mit Zeiger" >> $O/result.txt
chk(){ adb logcat -d -s DiziTV:* | grep -q "$1" && echo "OK $2" >> $O/result.txt || echo "FEHLT: $2" >> $O/result.txt; }
go "http://10.0.2.2:8000/werbung"; sleep 18; shot 50_werbung; chk "Werbung blockiert: https://googleads" "Werbeserver blockiert"; chk "blockiert: https://popads.net/weg" "Umleitung zu Werbung verhindert"; chk "Unsichtbare Werbeflaeche entfernt" "Unsichtbare Flaeche entfernt"
adb shell input keyevent DPAD_CENTER; sleep 3; adb shell input keyevent DPAD_CENTER; sleep 4; shot 51_klick; adb shell input keyevent BACK; sleep 2; shot 52_liste; chk "Quelle: MP4.*kurz.mp4" "Klick trifft das Video statt der Werbung"; adb logcat -d -s DiziTV:* > $O/werbung.txt
go "http://10.0.2.2:8000/fremd"; sleep 8; adb shell input keyevent DPAD_CENTER; sleep 3; adb shell input keyevent DPAD_CENTER; sleep 4; shot 53_nachfrage; chk "Nachfrage: https://example.com" "Nachfrage bei fremder Seite"; adb shell input keyevent DPAD_DOWN; sleep 1; adb shell input keyevent DPAD_CENTER; sleep 6; shot 54_geoeffnet; adb shell input keyevent BACK; sleep 1
adb shell input keyevent DPAD_RIGHT; adb shell input keyevent DPAD_RIGHT; sleep 1; shot 55_schalter; adb shell input keyevent DPAD_CENTER; sleep 8; shot 56_aus
go "http://10.0.2.2:8000/werbung"; sleep 9; chk "Werbung blockiert" "FALSCH: blockiert trotz Aus"; adb shell input keyevent DPAD_RIGHT; adb shell input keyevent DPAD_RIGHT; adb shell input keyevent DPAD_CENTER; sleep 5; shot 57_wieder_an
adb logcat -d | grep "Werbeblocker:" >> $O/werbung.txt
go "http://10.0.2.2:8000/gibtsnicht"; sleep 8; shot 44_404;
adb shell am start -n $P/.MainActivity -a android.intent.action.MAIN; adb shell input keyevent BACK; sleep 3; shot 46_home
adb logcat -d -b crash > $O/crash.txt; adb logcat -d | grep -E "ANR in|FATAL EXCEPTION" > $O/anr.txt; go "https://www.kanald.com.tr/canli-yayin"; sleep 30; shot 45_kanald_live; adb logcat -d -s DiziTV:* > $O/live.txt
cat $O/result.txt
true
