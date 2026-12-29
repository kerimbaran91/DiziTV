package com.kerim.dizitv;
import android.content.Context; import androidx.media3.common.C; import androidx.media3.common.Format; import androidx.media3.common.MimeTypes; import androidx.media3.exoplayer.*; import androidx.media3.exoplayer.audio.*;
import java.io.*; import java.nio.*; import java.util.*; import java.util.concurrent.*; import org.json.*;
/** Intro-Scan: hoert beim Anschauen mit, lernt das gemeinsame Stueck zweier Folgen und findet es in den naechsten wieder. Gespeichert werden nur Kennzahlen, kein Ton; alles bleibt auf dem Geraet. */
class IntroScan {
  interface Fund { void da(Ep e, int ab, int bis); void gelernt(int ms); void sponsor(Ep e, int ab, int bis); void sponsorGelernt(); }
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
  /** Sponsor-Stellen dieser Folge, je {ab, bis}. */
  static List<int[]> sponsoren(Context c, Series s, Ep e) { List<int[]> r = new ArrayList<int[]>(); JSONObject z = lies(ordner(c, s)).optJSONObject("sz"); JSONArray a = z == null ? null : z.optJSONArray(e.url); if (a != null) for (int i = 0; i + 1 < a.length(); i += 2) r.add(new int[]{a.optInt(i), a.optInt(i + 1)}); return r; }
  private static void merkeSponsor(File d, String url, int ab, int bis) { JSONObject o = lies(d); try { JSONObject z = o.optJSONObject("sz"); if (z == null) o.put("sz", z = new JSONObject()); JSONArray a = z.optJSONArray(url); if (a == null) z.put(url, a = new JSONArray()); for (int i = 0; i + 1 < a.length(); i += 2) if (Math.abs(a.optInt(i) - ab) < 3000) return; a.put(ab).put(bis); schreib(d, o); } catch (JSONException e) { } }
  static int[] ozet(Context c, Series s, Ep e) { JSONObject z = lies(ordner(c, s)).optJSONObject("oz"); JSONArray a = z == null ? null : z.optJSONArray(e.url); return a == null ? null : new int[]{a.optInt(0), a.optInt(1)}; }
  static void merkeOzet(Context c, Series s, Ep e, int ab, int bis) { final File d = ordner(c, s); final String u = e.url; EX.execute(() -> { JSONObject o = lies(d); try { JSONObject z = o.optJSONObject("oz"); if (z == null) o.put("oz", z = new JSONObject()); z.put(u, new JSONArray().put(ab).put(bis)); schreib(d, o); } catch (JSONException x) { } }); }
  /** So lange steht die Hinweistafel bei dieser Serie, 0 = noch nicht gemessen. */
  static int karte(Context c, Series s) { return lies(ordner(c, s)).optInt("kl"); }
  static void merkeKarte(Context c, Series s, int ms) { if (ms < 2000 || ms > 20000) return; final File d = ordner(c, s); EX.execute(() -> { JSONObject o = lies(d); try { schreib(d, o.put("kl", ms)); android.util.Log.i("DiziTV", "Hinweistafel: " + ms + " ms"); } catch (JSONException x) { } }); }
  /** Intro als Bezugspunkt: am besten die schon bekannten Zeiten beider Folgen, auch wenn es uebersprungen wurde. */
  private static int[] anker(JSONObject o, String a, String b, int[] sonst) { JSONObject z = o.optJSONObject("z"); JSONArray x = z == null ? null : z.optJSONArray(a), y = z == null ? null : z.optJSONArray(b); if (x == null || y == null) return sonst; return new int[]{x.optInt(0) / 50, y.optInt(0) / 50, Math.max(1, (x.optInt(1) - x.optInt(0)) / 50)}; }
  static String standSponsor(Context c, Series s) { File d = ordner(c, s); List<File> l = dateien(d, "s"); if (!l.isEmpty()) return "Sponsor erkannt, 0:" + String.format(Locale.ROOT, "%02d", Math.min(59, Math.round(l.get(l.size() - 1).length() / 4f / Abdruck.PRO_S))) + " lang."; int n = dateien(d, "f").size(); if (n == 0 && lies(d).optBoolean("web")) return "Sponsor: im Player der Webseite nicht m\u00f6glich."; return n < 2 ? "Sponsor: h\u00f6rt mit, " + n + " von 2 Folgen." : "Sponsor: in " + n + " Folgen noch nichts Gleiches gefunden, h\u00f6rt weiter mit."; }
  private static void merke(File d, String was) { EX.execute(() -> { JSONObject o = lies(d); if (o.optBoolean(was)) return; try { schreib(d, o.put(was, true)); } catch (JSONException e) { } }); }
  static void web(Context c, Series s) { merke(ordner(c, s), "web"); }

  // ---------------- Eine Folge ----------------
  final Ep e; private final File d; private final Fund fund; private final int[] auf = new int[BIS]; private final List<int[]> muster = new ArrayList<int[]>(); private final List<Abdruck.Sucher> sucher = new ArrayList<Abdruck.Sucher>(); private final Abdruck ab; private volatile boolean gefunden, bereit, kennt; private boolean gesichert; volatile boolean zu; private int gehoert; private final boolean mitSponsor; private volatile boolean sGefunden, sKennt; private volatile int iBis; private volatile double vStand; private final List<int[]> sMuster = new ArrayList<int[]>(); private final List<Abdruck.Sucher> sSucher = new ArrayList<Abdruck.Sucher>();
  IntroScan(Context c, Series s, Ep ep, int introBis, boolean sponsor, boolean sBekannt, Fund f) { final boolean bekannt = introBis > 0; iBis = introBis; mitSponsor = sponsor; sGefunden = sBekannt; e = ep; d = ordner(c, s); fund = f; gefunden = bekannt; ab = new Abdruck(this::zahl);
    EX.execute(() -> { for (File x : dateien(d, "m")) try { int[] m = zahlen(x); muster.add(m); sucher.add(new Abdruck.Sucher(m)); } catch (IOException q) { } kennt = !muster.isEmpty(); if (mitSponsor) for (File x : dateien(d, "s")) try { int[] m = zahlen(x); sMuster.add(m); sSucher.add(new Abdruck.Sucher(m, 40)); } catch (IOException q) { } sKennt = !sMuster.isEmpty(); bereit = true; android.util.Log.i("DiziTV", "Intro-Scan: S" + e.season + " F" + e.num + ", gelernt " + muster.size() + (gefunden ? ", Zeit bekannt" : "")); }); }
  private void zahl(double ms, int w) {
    int i = (int) Math.round(ms * Abdruck.PRO_S / 1000); if (i < 0) return; if (i < BIS) { if (auf[i] == 0) gehoert++; auf[i] = w == 0 ? 1 : w; } else if (!gesichert) sichern();
    if (!gefunden && i <= BIS + 6000) suche(sucher, ms, w, "erkannt"); if (i <= BIS + 6000) sponsor(sSucher, ms, w);
  }
  private void sponsor(List<Abdruck.Sucher> l, double ms, int w) { if (sGefunden) return; for (int k = 0; k < l.size(); k++) { int p = l.get(k).zahl(w); if (p < 0) continue; sGefunden = true; final int von = Math.max(0, (int) (ms - (p - 1) * 1000.0 / Abdruck.PRO_S)), bis = von + sMuster.get(k).length * 1000 / Abdruck.PRO_S + 200; android.util.Log.i("DiziTV", "Sponsor erkannt: " + von + " bis " + bis + ", bei " + (int) ms); merkeSponsor(d, e.url, von, bis); Net.UI.post(() -> fund.sponsor(e, von, bis)); return; } }
  private void suche(List<Abdruck.Sucher> l, double ms, int w, String wie) {
    for (int k = 0; k < l.size(); k++) { int p = l.get(k).zahl(w); if (p < 0) continue; gefunden = true; final int von = Math.max(0, (int) (ms - (p - 1) * 1000.0 / Abdruck.PRO_S)), bis = von + muster.get(k).length * 1000 / Abdruck.PRO_S + 200; android.util.Log.i("DiziTV", "Intro " + wie + ": " + von + " bis " + bis + ", bei " + (int) ms); iBis = bis; merkeZeit(d, e.url, von, bis); Net.UI.post(() -> fund.da(e, von, bis)); return; }
  }
  private void sichern() {
    if (gesichert) return; gesichert = true; boolean wI = !gefunden, wS = mitSponsor && !sGefunden; if (!wI && !wS || gehoert < MINDEST) return;
    try { File f = new File(d, "f" + Integer.toHexString(e.url.hashCode()) + ".bin"); int n = BIS; while (n > 0 && auf[n - 1] == 0) n--; if (f.exists() && f.length() / 4 > n) return; roh(f, bytes(auf, 0, n)); JSONObject o = lies(d); JSONObject u = o.optJSONObject("u"); if (u == null) o.put("u", u = new JSONObject()); u.put(f.getName(), e.url); schreib(d, o); int[] neu = Arrays.copyOf(auf, n); long t = android.os.SystemClock.elapsedRealtime(); List<File> l = dateien(d, "f"); android.util.Log.i("DiziTV", "Intro-Scan: " + n / Abdruck.PRO_S + " s gemerkt, " + l.size() + " Folgen");
      for (int i = l.size() - 1; i >= 0; i--) { File g = l.get(i); if (g.getName().equals(f.getName())) continue; int[] alt = zahlen(g), r = Abdruck.gemeinsam(neu, alt); String au = u.optString(g.getName());
        if (wS) { int[] q = Abdruck.weitere(neu, alt, anker(o, e.url, au, r)); if (q != null) { wS = false; int len = q[2] * 1000 / Abdruck.PRO_S; roh(new File(d, "s" + System.currentTimeMillis() + ".bin"), bytes(neu, q[0], q[2])); List<File> m = dateien(d, "s"); while (m.size() > 5) m.remove(0).delete(); merkeSponsor(d, e.url, q[0] * 50, q[0] * 50 + len + 200); if (au.length() > 0) merkeSponsor(d, au, q[1] * 50, q[1] * 50 + len + 200); android.util.Log.i("DiziTV", "Sponsor gelernt: " + len + " ms, hier ab " + q[0] * 50 + ", vorher ab " + q[1] * 50); Net.UI.post(fund::sponsorGelernt); } }
        if (r == null || !wI) { if (!wI && !wS) { f.delete(); g.delete(); return; } continue; } wI = false;
        roh(new File(d, "m" + System.currentTimeMillis() + ".bin"), bytes(neu, r[0], r[2])); List<File> m = dateien(d, "m"); while (m.size() > 3) m.remove(0).delete(); int len = r[2] * 1000 / Abdruck.PRO_S; merkeZeit(d, e.url, r[0] * 50, r[0] * 50 + len + 200); if (au.length() > 0) merkeZeit(d, au, r[1] * 50, r[1] * 50 + len + 200); if (!wS) { f.delete(); g.delete(); }
        android.util.Log.i("DiziTV", "Intro gelernt: " + len + " ms, hier ab " + r[0] * 50 + ", vorher ab " + r[1] * 50 + ", Vergleich " + (android.os.SystemClock.elapsedRealtime() - t) + " ms"); Net.UI.post(() -> fund.gelernt(len)); if (!wS) return; }
      android.util.Log.i("DiziTV", (wI ? "Intro-Scan: nichts Gemeinsames, Vergleich " : "Intro-Scan: noch kein Sponsor, Vergleich ") + (android.os.SystemClock.elapsedRealtime() - t) + " ms"); while (l.size() > 4) l.remove(0).delete();
    } catch (Exception x) { android.util.Log.w("DiziTV", "Intro-Scan: " + x); }
  }
  /** Folge verlassen: Gehoertes sichern und vergleichen. */
  void ende() { if (zu) return; zu = true; EX.execute(this::sichern); }

  // ---------------- Mithoeren zwischen Decoder und Lautsprecher: liest nur, der Ton laeuft unveraendert weiter ----------------
  DefaultRenderersFactory renderer(Context c) { return new DefaultRenderersFactory(c) { @Override protected AudioSink buildAudioSink(Context x, boolean f, boolean p) { AudioSink s = super.buildAudioSink(x, f, p); return s == null ? null : new Ohr(s); } }; }
  /** Rechnet den Ton auf 12000 Hz um und reicht ihn stueckweise weiter. */
  static abstract class Fluss {
    boolean pcm, kaputt; volatile long versatz = C.TIME_UNSET; private int hz = 48000, ch = 2, teil, zahl, n; private volatile long soll = Long.MIN_VALUE; private float summe; private float[] puffer = new float[2400]; private double start; private boolean frisch; final java.util.concurrent.atomic.AtomicInteger warte = new java.util.concurrent.atomic.AtomicInteger();
    void format(Format f) { pcm = MimeTypes.AUDIO_RAW.equals(f.sampleMimeType) && f.pcmEncoding == C.ENCODING_PCM_16BIT && f.sampleRate >= 16000 && f.channelCount > 0; hz = f.sampleRate; ch = f.channelCount; soll = Long.MIN_VALUE; }
    void sprung() { soll = Long.MIN_VALUE; } boolean voll() { return warte.get() > 20; }
    void hoere(ByteBuffer b, long us) {
      if (!pcm || kaputt) return; if (Math.abs(us - soll) > 60000 || soll == Long.MIN_VALUE) { n = 0; summe = 0; teil = zahl = 0; frisch = true; start = (us - (versatz != C.TIME_UNSET ? versatz : us >= 1000000000000L ? 1000000000000L : 0)) / 1000.0; }
      ByteBuffer q = b.duplicate().order(ByteOrder.nativeOrder()); int fr = q.remaining() / 2 / ch, o = q.position(); int k = Math.min(ch, 2); soll = us + fr * 1000000L / hz;
      for (int i = 0; i < fr; i++) { int x = q.getShort(o); if (k == 2) x = (x + q.getShort(o + 2)) / 2; o += ch * 2; summe += x; zahl++; teil += Abdruck.SR; if (teil >= hz) { teil -= hz; puffer[n++] = summe / zahl; summe = 0; zahl = 0; if (n == puffer.length) raus(); } }
    }
    private void raus() { final float[] p = puffer; final boolean f = frisch; final double t = start; puffer = new float[2400]; n = 0; frisch = false; if (warte.get() > 100) { soll = Long.MIN_VALUE; return; } warte.incrementAndGet(); EX.execute(() -> { warte.decrementAndGet(); stueck(p, f, t); }); }
    abstract void stueck(float[] p, boolean neu, double ms);
  }
  private final Fluss fluss = new Fluss() { void stueck(float[] p, boolean neu, double t) { if (neu) { ab.neu(t); for (Abdruck.Sucher s : sucher) s.neu(); for (Abdruck.Sucher s : sSucher) s.neu(); android.util.Log.i("DiziTV", "Intro-Scan: Ton ab " + (int) t + " ms"); } for (float x : p) ab.ton(x); } };
  /** Zweites Ohr fuer das Vorauslauschen, sucht nur und zeichnet nichts auf. */
  Fluss vorausFluss() { return new Fluss() { private List<Abdruck.Sucher> s; private List<Abdruck.Sucher> s2 = new ArrayList<Abdruck.Sucher>(); private final Abdruck a = new Abdruck((ms, w) -> { vStand = ms; if (!gefunden) suche(s, ms, w, "voraus erkannt"); sponsor(s2, ms, w); }); void stueck(float[] p, boolean neu, double t) { if (!suchtNoch()) return; if (s == null) { s = new ArrayList<Abdruck.Sucher>(); for (int[] m : muster) s.add(new Abdruck.Sucher(m)); for (int[] m : sMuster) s2.add(new Abdruck.Sucher(m, 40)); } if (neu) { a.neu(t); for (Abdruck.Sucher x : s) x.neu(); for (Abdruck.Sucher x : s2) x.neu(); } for (float x : p) a.ton(x); } }; }
  /** Etwas gelernt, aber in dieser Folge noch nicht gefunden. */
  boolean suchtNoch() { return bereit && !zu && (kennt && !gefunden || mitSponsor && sKennt && !sGefunden && !(gefunden && iBis > 0 && vStand > iBis + 60000)); }
  private class Ohr extends ForwardingAudioSink {
    private boolean offen;
    Ohr(AudioSink s) { super(s); }
    @Override public void configure(Format f, int size, int[] map) throws AudioSink.ConfigurationException { super.configure(f, size, map); fluss.format(f); android.util.Log.i("DiziTV", "Intro-Scan hoert " + f.sampleMimeType + " " + f.sampleRate + " Hz, " + f.channelCount + " Kanaele" + (fluss.pcm ? "" : ": nicht lesbar")); if (!fluss.pcm) merke(d, "ohne"); }
    @Override public void setOutputStreamOffsetUs(long us) { fluss.versatz = us; super.setOutputStreamOffsetUs(us); }
    @Override public void flush() { offen = false; fluss.sprung(); super.flush(); } @Override public void reset() { offen = false; fluss.sprung(); super.reset(); }
    @Override public boolean handleBuffer(ByteBuffer b, long us, int units) throws AudioSink.InitializationException, AudioSink.WriteException { if (!offen && !zu) try { fluss.hoere(b, us); } catch (Throwable t) { fluss.kaputt = true; android.util.Log.w("DiziTV", "Intro-Scan aus: " + t); } boolean fertig = super.handleBuffer(b, us, units); offen = !fertig; return fertig; }
  }
}
