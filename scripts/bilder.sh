#!/bin/bash
# Seriencover und Folgenbilder: Bild der Seite, Standbild aus dem Video, Bestand nach Update.
adb(){ timeout 60 "$(which adb)" "$@"; }
O=uit; mkdir -p $O; P=com.kerim.dizitv; adb logcat -G 8M; S=http://10.0.2.2:8000
shot(){ adb exec-out screencap -p > $O/$1.png; }
lg(){ adb logcat -d -s DiziTV:*; }
k(){ for x in "$@"; do adb shell input keyevent $x; sleep 0.8; done; }
wart(){ for i in $(seq $2); do lg | grep -qE -- "$1" && return 0; sleep 1; done; return 1; }
pruef(){ if wart "$1" $2; then echo "OK $3" >> $O/result.txt; else echo "FEHLT: $3" >> $O/result.txt; lg | grep -v Messung | tail -6 >> $O/result.txt; fi; }
sichern(){ { echo "== $1"; lg; } >> $O/protokoll.txt; }
send(){ adb logcat -c; adb shell am start -n $P/.MainActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$S/$1" > /dev/null; }
adb install -r /tmp/test.apk; adb shell am start -n $P/.MainActivity; sleep 45; adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 6
send bilder2; pruef "Folgen fertig: 4" 40 "Serie ohne Bilder eingelesen"; for i in 1 2 3 4; do pruef "Bild Bilder2 S1 F$i: fertig, Standbild" 60 "Standbild Folge $i"; done; lg | grep "Bild Bilder2 S1 F2" >> $O/zeiten.txt; sleep 3; shot 01_ohne_bilder; sichern b2
k BACK; pruef "Bild Cover Bilder2: fertig" 40 "Cover aus einer Folge"; sleep 2; shot 02_start
send bilder1; wart "Folgen fertig: 4" 40; pruef "Bild Bilder1 S1 F1: fertig" 60 "Folgenbild neben vorhandener Serie"; k BACK; pruef "Bild Cover Bilder1: fertig, Serienseite" 40 "Cover aus den Seitendaten"; sleep 2; shot 03_hochkant; sichern b1
send bilder3; wart "Folgen fertig: 4" 40; for i in 1 4; do pruef "Bild Bilder3 S1 F$i: fertig, Folgenseite" 60 "Bild von der Folgenseite $i"; done; sleep 2; shot 04_folgenseite; sichern b3; k BACK
send bilder4; wart "Folgen fertig: 4" 40; pruef "Bild Bilder4 S1 F1: nicht moeglich" 70 "Nur Webseiten-Player: sauber uebersprungen"; sleep 1; shot 05_nurseite
# Wiedergabe hat Vorrang: mitten in der Bildersuche starten
sichern b4; adb logcat -c; k DPAD_CENTER; pruef "Seitenaufruf|Uebergabe" 10 "Wiedergabe unterbricht die Bildersuche"; sleep 12; lg | grep -c "Bild Bilder4" > $O/waehrend.txt; [ "$(cat $O/waehrend.txt)" -le 1 ] && echo "OK Waehrend der Wiedergabe keine Bildersuche" >> $O/result.txt || echo "FEHLT: Bildersuche waehrend der Wiedergabe" >> $O/result.txt; sichern b4b; k BACK BACK BACK
# Bilder bleiben nach Neustart
adb shell am force-stop $P; adb logcat -c; adb shell am start -n $P/.MainActivity > /dev/null; sleep 14; shot 06_neustart; lg | grep -E "Bild (Cover )?Bilder[123]" > $O/doppelt.txt; [ -s $O/doppelt.txt ] && echo "FEHLT: Bilder nach Neustart erneut gesucht" >> $O/result.txt || echo "OK Bilder bleiben nach Neustart" >> $O/result.txt
# Folgen aktualisieren
send bilder2; wart "Folgen fertig: 4" 40; sleep 4; adb logcat -c; k DPAD_RIGHT DPAD_RIGHT DPAD_CENTER; pruef "Folgen fertig: 4" 40 "Folgen aktualisieren geht weiter"; sleep 4; shot 07_aktualisiert
# Beim Anschauen im Player der Webseite entsteht das Bild nebenbei
send bau/nurseite; wart "Folgen fertig: 2" 40; sleep 2; k DPAD_CENTER; sleep 12; k DPAD_CENTER; wart "erstes Bild" 40; sleep 2; k DPAD_CENTER; wart "Quelle gewaehlt" 10; echo "Beim Anschauen: $(lg | grep -o "Laenge.*" | tail -1)" >> $O/zeiten.txt; sleep 14; lg | grep "beim Anschauen" >> $O/zeiten.txt; shot 11_schauen; sichern schauen; k BACK BACK; sleep 2; shot 12_danach
# Update: schon gespeicherte Serie
adb uninstall $P > /dev/null; adb install /tmp/alt2121.apk; adb shell am start -n $P/.MainActivity > /dev/null; sleep 8; send bilder2; wart "Folgen fertig: 4" 60; sleep 3; k BACK; sleep 2; shot 08_alt; adb install -r /tmp/test.apk; adb logcat -c; adb shell am start -n $P/.MainActivity > /dev/null; pruef "Bild Cover Bilder2: fertig" 60 "Gespeicherte Serie: Cover ergaenzt"; k DPAD_CENTER; pruef "Bild Bilder2 S1 F4: fertig" 90 "Gespeicherte Serie: Folgenbilder ergaenzt"; sleep 2; shot 09_nach_update; k BACK; sleep 3; shot 10_start; sichern update
adb logcat -d -b crash > $O/crash.txt; cat $O/result.txt; true
