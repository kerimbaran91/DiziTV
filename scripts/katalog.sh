#!/bin/bash
# Videokatalog mit der Fernbedienung, danach Update von 2.3 mit vorhandenen Daten.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
pruef(){ if wart "$1" $2; then echo "OK $3" >> $O/result.txt; else echo "FEHLT: $3" >> $O/result.txt; lg | tail -6 >> $O/result.txt; fi; }
sichern(){ { echo "== $1"; lg; } >> $O/protokoll.txt; }
S=http://10.0.2.2:8000
adb install -r /tmp/test.apk; adb shell am start -n $P/.MainActivity; sleep 45; adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 6; shot 01_hinzufuegen
kat(){ # Dialog "Seite hinzufuegen": Adresse eintippen, dritter Knopf
  adb shell am force-stop $P; adb shell pm clear $P > /dev/null; adb shell am start -n $P/.MainActivity > /dev/null; sleep 6; k DPAD_UP; adb shell input text "$1"; sleep 1; adb shell input keyevent BACK; sleep 1; k DPAD_DOWN DPAD_DOWN DPAD_DOWN; [ -n "$2" ] && shot "$2"; adb logcat -c; k DPAD_CENTER; }
kat "$S/kat/suche" 02_knopf; pruef "Katalog: erste Kacheln" 30 "Suchergebnisse als Katalog"; sleep 4; shot 03_katalog; lg | grep "erste Kacheln" >> $O/zeiten.txt
for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18; do k DPAD_DOWN; done; pruef "Katalog: 72 Videos" 30 "Laedt beim Blaettern nach"; for i in 1 2 3 4 5 6 7 8 9 10; do k DPAD_DOWN; done; pruef "Katalog vollstaendig: 96" 40 "Alle vier Seiten, dann Schluss"; shot 04_unten; lg | grep -c "Quelle" >> $O/zeiten.txt
k DPAD_UP DPAD_UP DPAD_RIGHT; shot 05_auswahl; sichern suche; adb logcat -c; k DPAD_CENTER; pruef "erstes Bild" 40 "Kachel spielt"; K=$(lg | grep -oP "Kachel: .*id=\K\d+" | tail -1); pruef "Folgenquelle: .*haupt(.m3u8\?id)?=$K" 2 "Richtiges Hauptvideo (Kachel $K)"; lg | grep -E "erstes Bild" >> $O/zeiten.txt; sleep 2; shot 06_spielt; sichern film
k DPAD_DOWN DPAD_DOWN; shot 07_knoepfe; k DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_CENTER; sleep 2; shot 08_qualitaet; k DPAD_DOWN DPAD_DOWN DPAD_CENTER; pruef "Qualitaet: " 5 "Qualitaet im Player waehlbar"; sleep 6; k BACK; k BACK; sleep 2; shot 09_zurueck
adb logcat -c; k DPAD_CENTER; K2=$(lg | grep -oP "Kachel: .*id=\K\d+" | tail -1); [ "$K" = "$K2" ] && echo "OK Zurueck an derselben Kachel ($K)" >> $O/result.txt || echo "FEHLT: andere Kachel $K / $K2" >> $O/result.txt; wart "erstes Bild" 40; lg | grep -E "erstes Bild" >> $O/zeiten.txt; sleep 2; shot 10_fortsetzen; k BACK BACK; sleep 1; k BACK; sleep 2; shot 11_startseite
kurz(){ kat "$S/kat/suche"; wart "erste Kacheln" 30; sleep 3; k DPAD_DOWN DPAD_UP; for i in $(seq $1); do k DPAD_RIGHT; done; k DPAD_CENTER; }
kurz 4; K=$(lg | grep -oP "Kachel: .*id=\K\d+" | tail -1); pruef "Folgenquelle: .*haupt" 40 "Kurzes echtes Hauptvideo (Kachel $K)"; sleep 2; shot 12_kurz; sichern kurz
kat "$S/kat/endlos"; wart "erste Kacheln" 30; for i in $(seq 24); do k DPAD_DOWN; done; pruef "Katalog vollstaendig: 90|Katalog: 90 Videos" 60 "Endlosseite: 90 Videos"; sichern endlos
kat "$S/kat/knopf"; wart "erste Kacheln" 30; for i in $(seq 9); do k DPAD_DOWN; done; pruef "Katalog: 24 Videos" 40 "Mehr-laden-Knopf: 24 Videos"; shot 13_knopf; adb logcat -c; k DPAD_CENTER; pruef "Folgenquelle: .*haupt" 45 "Kachel ohne Adresse"; sleep 1; shot 14_knopffilm; sichern knopf
kat "$S/kat/serien"; wart "erste Kacheln" 30; sleep 3; shot 15_serien; k DPAD_DOWN DPAD_UP; k DPAD_CENTER; pruef "Folgen fertig: 50" 60 "Kachel fuehrt zur Serie"; sleep 2; shot 16_serie; k BACK; sleep 2; shot 17_wieder_katalog; sichern serien
kat "$S/leer"; pruef "Katalog vollstaendig: 0" 60 "Seite ohne Videos: Hinweis"; shot 18_leer; k BACK; sleep 1
adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$S/kat/film?id=1" > /dev/null; sleep 14; shot 19_quellen; k DPAD_UP DPAD_UP DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT; shot 20_knopf_alle; k DPAD_CENTER; sleep 5; shot 21_alle; sichern quellen; k BACK
# ---- Update von 2.3 auf die neue Version: Daten muessen bleiben ----
adb uninstall $P > /dev/null; adb install /tmp/alt23.apk; adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$S/wahl" > /dev/null; wart "Folgen fertig: 5" 60; sleep 2; k DPAD_CENTER; sleep 14; k DPAD_CENTER; wart "erstes Bild" 40; sleep 3; k DPAD_CENTER; wart "Quelle gewaehlt" 10 && echo "Vorbereitung 2.3: $(lg | grep -o 'gewaehlt: .*' | tail -1)" >> $O/zeiten.txt; sleep 14; k BACK; k BACK; sleep 2; shot 30_vor_update; k BACK; sleep 2
adb install -r /tmp/test.apk; adb logcat -c; adb shell am start -n $P/.MainActivity; sleep 8; shot 31_nach_update; k DPAD_CENTER; sleep 3; shot 32_serie; adb logcat -c; k DPAD_CENTER; pruef "erstes Bild" 40 "Nach Update: Fortsetzen spielt"; sleep 2; shot 33_fortgesetzt; adb logcat -c; k MEDIA_NEXT; pruef "Folgenquelle: S1 F2 .*ganz" 40 "Nach Update: gemerkte Quelle gilt weiter"; wart "erstes Bild" 20; shot 34_folge2; sichern update
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
