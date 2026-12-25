package com.kerim.dizitv;
import android.content.Context; import android.os.SystemClock; import android.util.Log; import java.io.*; import java.text.SimpleDateFormat; import java.util.*;
/** Zeitmessung vom Seitenaufruf bis zum Bild. Angezeigt und gespeichert wird sie nur im Debug-Modus. */
class Trace {
  static boolean on; static Trace cur; private final long t0 = SystemClock.elapsedRealtime(); private long last = t0; private final StringBuilder b = new StringBuilder(); private final Set<String> seen = new HashSet<String>(); final String name; private boolean saved;
  Trace(String n) { name = n; }
  static Trace start(String n) { return cur = new Trace(n); }
  long ms() { return SystemClock.elapsedRealtime() - t0; }
  synchronized void at(String s) { if (name.length() == 0) return; long t = SystemClock.elapsedRealtime(); String l = String.format(Locale.GERMANY, "%6d ms  (+%d)  %s", t - t0, t - last, s); last = t; b.append(l).append('\n'); Log.i("DiziTV", "Messung " + l.trim()); }
  /** Nur beim ersten Mal; gleich beginnende Meldungen (bis zum Doppelpunkt) zaehlen als dieselbe. */
  void once(String s) { int i = s.indexOf(':'); if (seen.add(i < 0 ? s : s.substring(0, i))) at(s); }
  synchronized String text() { return b.toString(); }
  void save(Context c) { if (!on || saved || name.length() == 0) return; saved = true; try { File f = file(c); String old = read(c); if (old.length() > 24000) old = old.substring(0, 24000); FileOutputStream o = new FileOutputStream(f); try { o.write((new SimpleDateFormat("d. MMM HH:mm:ss", Locale.GERMANY).format(new Date()) + "  " + name + "\n" + text() + "\n" + old).getBytes("UTF-8")); } finally { o.close(); } } catch (IOException e) { } }
  static File file(Context c) { return new File(c.getFilesDir(), "messungen.txt"); }
  static String read(Context c) { File f = file(c); if (!f.exists()) return ""; try { FileInputStream i = new FileInputStream(f); try { ByteArrayOutputStream o = new ByteArrayOutputStream(); Net.copy(i, o); return o.toString("UTF-8"); } finally { i.close(); } } catch (IOException e) { return ""; } }
}
