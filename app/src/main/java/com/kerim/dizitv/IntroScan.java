package com.kerim.dizitv;
import android.content.Context; import androidx.media3.common.C; import androidx.media3.common.Format; import androidx.media3.common.MimeTypes; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.audio.*;
import java.io.*; import java.nio.*; import java.util.*; import java.util.concurrent.*; import org.json.*;
/** Intro-Scan: hoert beim Anschauen mit, lernt das gemeinsame Stueck zweier Folgen und findet es in den naechsten wieder. Gespeichert werden nur Kennzahlen, kein Ton; alles bleibt auf dem Geraet. */
class IntroScan {
  interface Fund { void da(Ep e, int ab, int bis); void gelernt(int ms); }
  static final int BIS = 15 * 60 * Abdruck.PRO_S, MINDEST = 60 * Abdruck.PRO_S;
  private static final ExecutorService EX = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(() -> { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); r.run(); }, "IntroScan"); return t; });
  // ---------------- Gemerktes je Serie ----------------
  static File ordner(Context c, Series s) { return new File(c.getNoBackupFilesDir(), "intro/" + Integer.toHexString(s.id.hashCode()) + "_" + s.id.length()); }
  static void weg(Context c, Series s) { final File d = ordner(c, s); EX.execute(() -> { File[] l = d.listFiles(); if (l != null) for (File f : l) f.delete(); d.delete(); }); }
  private static JSONObject lies(File d) { try { return new JSONObject(new String(voll(new File(d, "stand.json")), "UTF-8")); } catch (Exception e) { return new JSONObject(); } }
  private static void schreib(File d, JSONObject o) { try { roh(new File(d, "stand.json"), o.toString().getBytes("UTF-8")); } catch (Exception e) { } }
  private static byte[] voll(File f) throws IOException { byte[] b = new byte[(int) f.length()]; DataInputStream i = new DataInputStream(new FileInputStream(f)); try { i.readFully(b); } finally { i.close(); } return b; }
  private static void roh(File f, byte[] b) throws IOException { f.getParentFile().mkdirs(); File t = new File(f.getPath() + ".neu"); FileOutputStream o = new FileOutputStream(t); try { o.write(b); } finally { o.close(); } if (!t.renameTo(f)) throw new IOException("Umbenennen"); }
  private static int[] zahlen(File f) throws IOException { IntBuffer b = ByteBuffer.wrap(voll(f)).asIntBuffer(); int[] r = new int[b.remaining()]; b.get(r); return r; }
  private static byte[] bytes(int[] a, int von, int n) { ByteBuffer b = ByteBuffer.allocate(n * 4); b.asIntBuffer().put(a, von, n); return b.array(); }
  private static List<File> dateien(File d, String art) { List<File> r = new ArrayList<File>(); File[] l = d.listFiles(); if (l != null) for (File f : l) if (f.getName().startsWith(art) && f.getName().endsWith(".bin")) r.add(f); Collections.sort(r, (x, y) -> Long.compare(x.lastModified(), y.lastModified())); return r; }
  /** Laenge des gelernten Intros in ms, 0 = noch nichts gelernt. */
  static int gelernt(Context c, Series s) { List<File> l = dateien(ordner(c, s), "m"); return l.isEmpty() ? 0 : (int) (l.get(l.size() - 1).length() / 4 * 1000 / Abdruck.PRO_S); }
  static String stand(Context c, Series s) {
    File d = ordner(c, s); int ms = gelernt(c, s); if (ms > 0) return "Intro erkannt, " + ms / 60000 + ":" + String.format(Locale.ROOT, "%02d", ms / 1000 % 60) + " lang."; JSONObject o = lies(d); int n = dateien(d, "f").size();
    if (n == 0 && o.optBoolean("web")) return "Diese Serie l\u00e4uft im Player der Webseite. Dort kann die App nicht mith\u00f6ren, bitte die Minute einstellen."; if (n == 0 && o.optBoolean("ohne")) return "Der Ton dieser Serie l\u00e4sst sich nicht mith\u00f6ren, bitte die Minute einstellen.";
    return n < 2 ? "H\u00f6rt bei den ersten Folgen mit (" + n + " von 2). Das Intro dabei einmal ganz laufen lassen." : "In " + n + " Folgen noch kein gleiches Intro gefunden. H\u00f6rt weiter mit.";
  }
  /** Schon bekannte Zeiten dieser Folge: {ab, bis} oder null. */
  static int[] zeiten(Context c, Series s, Ep e) { JSONObject z = lies(ordner(c, s)).optJSONObject("z"); JSONArray a = z == null ? null : z.optJSONArray(e.url); return a == null ? null : new int[]{a.optInt(0), a.optInt(1)}; }
  private static void merkeZeit(File d, String url, int ab, int bis) { JSONObject o = lies(d); try { JSONObject z = o.optJSONObject("z"); if (z == null) o.put("z", z = new JSONObject()); z.put(url, new JSONArray().put(ab).put(bis)); schreib(d, o); } catch (JSONException e) { } }
  private static void merke(File d, String was) { EX.execute(() -> { JSONObject o = lies(d); if (o.optBoolean(was)) return; try { schreib(d, o.put(was, true)); } catch (JSONException e) { } }); }
  static void web(Context c, Series s) { merke(ordner(c, s), "web"); }

  // ---------------- Eine Folge ----------------
  final Ep e; private final File d; private final Fund fund; private final int[] auf = new int[BIS]; private final List<int[]> muster = new ArrayList<int[]>(); private final List<Abdruck.Sucher> sucher = new ArrayList<Abdruck.Sucher>(); private final Abdruck ab; private boolean gefunden, gesichert, bereit; volatile boolean zu; private int gehoert;
  IntroScan(Context c, Series s, Ep ep, boolean bekannt, Fund f) { e = ep; d = ordner(c, s); fund = f; gefunden = bekannt; ab = new Abdruck(this::zahl);
    EX.execute(() -> { for (File x : dateien(d, "m")) try { int[] m = zahlen(x); muster.add(m); sucher.add(new Abdruck.Sucher(m)); } catch (IOException q) { } bereit = true; android.util.Log.i("DiziTV", "Intro-Scan: S" + e.season + " F" + e.num + ", gelernt " + muster.size() + (gefunden ? ", Zeit bekannt" : "")); }); }
  private void zahl(double ms, int w) {
    int i = (int) Math.round(ms * Abdruck.PRO_S / 1000); if (i < 0) return; if (i < BIS) { if (auf[i] == 0) gehoert++; auf[i] = w == 0 ? 1 : w; } else if (!gesichert) sichern();
    if (gefunden || i > BIS + 6000) return; for (int k = 0; k < sucher.size(); k++) { int p = sucher.get(k).zahl(w); if (p < 0) continue; gefunden = true; final int von = Math.max(0, (int) (ms - (p - 1) * 1000.0 / Abdruck.PRO_S)), bis = von + muster.get(k).length * 1000 / Abdruck.PRO_S + 200; android.util.Log.i("DiziTV", "Intro erkannt: " + von + " bis " + bis + ", bei " + (int) ms); merkeZeit(d, e.url, von, bis); Net.UI.post(() -> fund.da(e, von, bis)); return; }
  }
  private void sichern() {
    if (gesichert) return; gesichert = true; if (gefunden || gehoert < MINDEST) return;
    try { File f = new File(d, "f" + Integer.toHexString(e.url.hashCode()) + ".bin"); int n = BIS; while (n > 0 && auf[n - 1] == 0) n--; if (f.exists() && f.length() / 4 > n) return; roh(f, bytes(auf, 0, n)); JSONObject o = lies(d); JSONObject u = o.optJSONObject("u"); if (u == null) o.put("u", u = new JSONObject()); u.put(f.getName(), e.url); schreib(d, o); int[] neu = Arrays.copyOf(auf, n); long t = android.os.SystemClock.elapsedRealtime(); List<File> l = dateien(d, "f"); android.util.Log.i("DiziTV", "Intro-Scan: " + n / Abdruck.PRO_S + " s gemerkt, " + l.size() + " Folgen");
      for (int i = l.size() - 1; i >= 0; i--) { File g = l.get(i); if (g.getName().equals(f.getName())) continue; int[] alt = zahlen(g), r = Abdruck.gemeinsam(neu, alt); if (r == null) continue;
        roh(new File(d, "m" + System.currentTimeMillis() + ".bin"), bytes(neu, r[0], r[2])); List<File> m = dateien(d, "m"); while (m.size() > 3) m.remove(0).delete(); int len = r[2] * 1000 / Abdruck.PRO_S; merkeZeit(d, e.url, r[0] * 50, r[0] * 50 + len + 200); String au = u.optString(g.getName()); if (au.length() > 0) merkeZeit(d, au, r[1] * 50, r[1] * 50 + len + 200); f.delete(); g.delete();
        android.util.Log.i("DiziTV", "Intro gelernt: " + len + " ms, hier ab " + r[0] * 50 + ", vorher ab " + r[1] * 50 + ", Vergleich " + (android.os.SystemClock.elapsedRealtime() - t) + " ms"); Net.UI.post(() -> fund.gelernt(len)); return; }
      android.util.Log.i("DiziTV", "Intro-Scan: nichts Gemeinsames, Vergleich " + (android.os.SystemClock.elapsedRealtime() - t) + " ms"); while (l.size() > 4) l.remove(0).delete();
    } catch (Exception x) { android.util.Log.w("DiziTV", "Intro-Scan: " + x); }
  }
  /** Folge verlassen: Gehoertes sichern und vergleichen. */
  void ende() { if (zu) return; zu = true; EX.execute(this::sichern); }

  // ---------------- Mithoeren zwischen Decoder und Lautsprecher: liest nur, der Ton laeuft unveraendert weiter ----------------
  DefaultRenderersFactory renderer(Context c) { return new DefaultRenderersFactory(c) { @Override protected AudioSink buildAudioSink(Context x, boolean f, boolean p) { AudioSink s = super.buildAudioSink(x, f, p); return s == null ? null : new Ohr(s); } }; }
  private final java.util.concurrent.atomic.AtomicInteger warte = new java.util.concurrent.atomic.AtomicInteger();
  private class Ohr extends ForwardingAudioSink {
    private boolean pcm, offen, kaputt; private int hz = 48000, ch = 2, teil, zahl; private long versatz = C.TIME_UNSET, soll = Long.MIN_VALUE; private float summe; private float[] puffer = new float[2400]; private int n; private double start; private boolean frisch;
    Ohr(AudioSink s) { super(s); }
    @Override public void configure(Format f, int size, int[] map) throws AudioSink.ConfigurationException { super.configure(f, size, map); pcm = MimeTypes.AUDIO_RAW.equals(f.sampleMimeType) && f.pcmEncoding == C.ENCODING_PCM_16BIT && f.sampleRate >= 16000 && f.channelCount > 0; hz = f.sampleRate; ch = f.channelCount; soll = Long.MIN_VALUE; android.util.Log.i("DiziTV", "Intro-Scan hoert " + f.sampleMimeType + " " + hz + " Hz, " + ch + " Kanaele" + (pcm ? "" : ": nicht lesbar")); if (!pcm) merke(d, "ohne"); }
    @Override public void setOutputStreamOffsetUs(long us) { versatz = us; super.setOutputStreamOffsetUs(us); }
    @Override public void flush() { offen = false; soll = Long.MIN_VALUE; super.flush(); } @Override public void reset() { offen = false; soll = Long.MIN_VALUE; super.reset(); }
    @Override public boolean handleBuffer(ByteBuffer b, long us, int units) throws AudioSink.InitializationException, AudioSink.WriteException { if (pcm && !offen && !kaputt && !zu) try { hoere(b, us); } catch (Throwable t) { kaputt = true; android.util.Log.w("DiziTV", "Intro-Scan aus: " + t); } boolean fertig = super.handleBuffer(b, us, units); offen = !fertig; return fertig; }
    private void hoere(ByteBuffer b, long us) {
      if (Math.abs(us - soll) > 60000 || soll == Long.MIN_VALUE) { n = 0; summe = 0; teil = zahl = 0; frisch = true; start = (us - (versatz != C.TIME_UNSET ? versatz : us >= 1000000000000L ? 1000000000000L : 0)) / 1000.0; }
      ByteBuffer q = b.duplicate().order(ByteOrder.nativeOrder()); int fr = q.remaining() / 2 / ch, o = q.position(); int k = Math.min(ch, 2); soll = us + fr * 1000000L / hz;
      for (int i = 0; i < fr; i++) { int x = q.getShort(o); if (k == 2) x = (x + q.getShort(o + 2)) / 2; o += ch * 2; summe += x; zahl++; teil += Abdruck.SR; if (teil >= hz) { teil -= hz; puffer[n++] = summe / zahl; summe = 0; zahl = 0; if (n == puffer.length) raus(); } }
    }
    private void raus() { final float[] p = puffer; final boolean f = frisch; final double t = start; puffer = new float[2400]; n = 0; frisch = false; if (warte.get() > 100) { soll = Long.MIN_VALUE; return; } warte.incrementAndGet(); EX.execute(() -> { warte.decrementAndGet(); if (f) { ab.neu(t); for (Abdruck.Sucher s : sucher) s.neu(); android.util.Log.i("DiziTV", "Intro-Scan: Ton ab " + (int) t + " ms"); } for (float x : p) ab.ton(x); }); }
  }
}
