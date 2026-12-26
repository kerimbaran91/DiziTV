package com.kerim.dizitv;
import android.content.Context; import android.widget.FrameLayout; import java.util.*;
/** Bildflaeche des Players: eigener Player (Vid) oder der Player der Webseite (WebVid). */
abstract class Bild extends FrameLayout {
  interface Cb { void ready(); void picture(); void buffering(boolean on); void error(String m); void ended(); }
  Bild(Context c) { super(c); }
  abstract boolean isLive(); abstract boolean isPlaying(); abstract void pause(); abstract void start(); abstract int getCurrentPosition(); abstract int getDuration(); abstract void seekTo(int ms); abstract void stopPlayback();
  /** Was wirklich ankommt: 1 = Bild, 2 = Ton. */
  abstract int tracks();
  /** Bildgroesse, falls bekannt. */
  String size() { return ""; }
  /** Waehlbare Bildhoehen, groesste zuerst. */
  List<Integer> heights() { return new ArrayList<Integer>(); }
  /** 0 oder kleiner = automatisch. */
  void quality(int h) { }
  /** Laesst sich spulen? Livestreams ohne Rueckspulbereich nicht. */
  abstract boolean canSeek();
  /** Bildformat: 0 Original, 1 Vollbild (beschnitten), 2 staerker vergroessert, 3 gestreckt. Nur Anzeige, die Wiedergabe laeuft weiter. */
  void format(int f) { }
}
