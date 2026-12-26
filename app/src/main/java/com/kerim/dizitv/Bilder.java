package com.kerim.dizitv;
import android.content.*; import android.graphics.*; import android.os.*; import android.util.*; import android.view.*; import android.webkit.CookieManager; import android.widget.ImageView;
import java.io.*; import java.net.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*; import org.json.*;
/**
 * Fehlende Seriencover und Folgenbilder ergaenzen. Nur fuer den Serienbereich: Katalog, Vorschlaege und Einzelvideos kennen diese Klasse nicht.
 * Vorhandene Bilder bleiben. Gesucht wird im Hintergrund, immer nur ein Auftrag, sichtbare zuerst, und nie waehrend Wiedergabe, Scan oder Fernbedienungseingaben.
 */
class Bilder {
  private static class Auftrag { Series s; Ep e; String key; }
  private final MainActivity act; private final File dir; private final SharedPreferences fehl; private final ExecutorService laden = Executors.newFixedThreadPool(2), netz = Executors.newSingleThreadExecutor(); private String ua;
  private final Map<ImageView,Auftrag> sicht = new WeakHashMap<ImageView,Auftrag>(); private final ArrayDeque<Auftrag> q = new ArrayDeque<Auftrag>(); private Auftrag jetzt; private Scanner sc; private Standbild still; private int lauf;
  private final Set<String> tot = Collections.synchronizedSet(new HashSet<String>()); // Adressen, die kein Bild liefern
  private final Map<String,String> gleich = new HashMap<String,String>(); // Serie -> Bild, das jede Folgenseite angibt
  private final LruCache<String,Bitmap> mem = new LruCache<String,Bitmap>(12 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } };
  Bilder(MainActivity a) { act = a; File base = a.getNoBackupFilesDir(); dir = new File(base == null ? a.getFilesDir() : base, "bilder"); dir.mkdirs(); fehl = a.getSharedPreferences("bilder", 0); }

  // ---------------- Anzeigen ----------------
  private static String hash(String t) { try { StringBuilder h = new StringBuilder(); for (byte x : java.security.MessageDigest.getInstance("MD5").digest(t.getBytes("UTF-8"))) h.append(String.format("%02x", x)); return h.toString(); } catch (Exception e) { return Integer.toHexString(t.hashCode()); } }
  private static String key(Series s, Ep e) { return e == null ? "c" + hash(s.id) : "f" + hash(s.id + "|" + e.url); }
  private File datei(String key) { return new File(dir, key + ".jpg"); }
  /** Kein eigenes Folgenbild: leer, oder beim Einlesen nur mit dem Seriencover gefuellt. */
  private static boolean fehlt(Series s, Ep e) { return e.img.length() == 0 || e.leer || s.web() && e.img.equals(s.img); }
  /** e = null: Seriencover. ganz = hochkantes Cover vollstaendig zeigen statt beschneiden. */
  void zeige(final ImageView v, final Series s, final Ep e, final boolean ganz) {
    final Auftrag a = new Auftrag(); a.s = s; a.e = e; a.key = key(s, e); final String tag = "b:" + a.key + ganz; if (laden.isShutdown()) return; boolean neu = !tag.equals(v.getTag()); sicht.put(v, a); if (neu) { v.setTag(tag); v.setImageDrawable(null); }
    if (!neu) return; Bitmap m = mem.get(tag); if (m != null) { v.setImageBitmap(m); return; }
    final String eigen = e == null ? s.img : fehlt(s, e) ? "" : e.img, ref = e == null ? seite(s) : e.page.length() > 0 ? e.page : e.url;
    laden.execute(() -> { Bitmap b = eigen.length() > 0 ? lade(eigen, ref) : null; if (b == null) b = datei(a.key, 480); final boolean gut = b != null; if (b == null && e != null) { b = s.img.length() > 0 ? lade(s.img, seite(s)) : null; if (b == null) b = datei(key(s, null), 480); } if (b != null && e == null && ganz && b.getWidth() < b.getHeight() * 1.25f) b = rahmen(b); final Bitmap x = b;
      Net.UI.post(() -> { if (x != null && gut) mem.put(tag, x); if (tag.equals(v.getTag()) && x != null) v.setImageBitmap(x); if (!gut) wunsch(a); }); });
  }
  /** Hochkantes Cover ohne Beschnitt: in der Mitte vollstaendig, dahinter dasselbe Bild unscharf. */
  private static Bitmap rahmen(Bitmap b) { Bitmap r = Bitmap.createBitmap(480, 270, Bitmap.Config.RGB_565); Canvas c = new Canvas(r); Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); int h = Math.max(1, b.getWidth() * 9 / 16), y = Math.max(0, (b.getHeight() - h) / 2); Bitmap k = Bitmap.createScaledBitmap(Bitmap.createBitmap(b, 0, y, b.getWidth(), Math.min(h, b.getHeight() - y)), 24, 14, true); c.drawBitmap(k, null, new Rect(0, 0, 480, 270), p); c.drawColor(0x99000000); int w = 270 * b.getWidth() / b.getHeight(); c.drawBitmap(b, null, new Rect((480 - w) / 2, 0, (480 + w) / 2, 270), p); return r; }
  private Bitmap datei(String key, int max) { File f = datei(key); if (!f.exists()) return null; try { return BitmapFactory.decodeFile(f.getPath()); } catch (OutOfMemoryError e) { return null; } }
  /** Erst wie bisher; gibt der Server das Bild so nicht frei, mit den Angaben, die auch der Browser mitschickt. */
  private Bitmap lade(String u, String ref) {
    if (tot.contains(u)) return null; if (u.startsWith("http")) { Bitmap b = Net.load(u); if (b != null) return b; } File f = datei("x" + hash(u)); if (f.exists()) return datei("x" + hash(u), 480); byte[] d = holen(u, ref, 6 << 20); Bitmap b = d == null ? null : bild(d, 480); if (b == null) { tot.add(u); return null; } sichern(b, f); return b;
  }
  private static Bitmap bild(byte[] d, int breit) { try { BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o); if (o.outWidth <= 0) return null; int s = 1; while (o.outWidth / (s * 2) >= breit) s *= 2; o = new BitmapFactory.Options(); o.inSampleSize = s; o.inPreferredConfig = Bitmap.Config.RGB_565; return BitmapFactory.decodeByteArray(d, 0, d.length, o); } catch (Throwable e) { return null; } }
  private static boolean sichern(Bitmap b, File f) { File t = new File(f.getPath() + ".neu"); try { FileOutputStream o = new FileOutputStream(t); try { b.compress(Bitmap.CompressFormat.JPEG, 84, o); } finally { o.close(); } return t.renameTo(f); } catch (IOException e) { t.delete(); return false; } }
  private byte[] holen(String u, String ref, int max) {
    try { if (u.startsWith("data:")) { int i = u.indexOf(','); return u.substring(0, i).contains("base64") ? android.util.Base64.decode(u.substring(i + 1), 0) : null; } if (!u.startsWith("http")) return null;
      for (int k = 0; k < 6; k++) { HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection(); c.setInstanceFollowRedirects(false); c.setConnectTimeout(9000); c.setReadTimeout(12000); if (ua != null) c.setRequestProperty("User-Agent", ua); if (ref != null && ref.startsWith("http")) c.setRequestProperty("Referer", ref); c.setRequestProperty("Accept-Language", "tr,de;q=0.9,en;q=0.7"); String ck = CookieManager.getInstance().getCookie(u); if (ck != null) c.setRequestProperty("Cookie", ck);
        try { int r = c.getResponseCode(); if (r >= 300 && r < 400 && c.getHeaderField("Location") != null) { u = new URL(new URL(u), c.getHeaderField("Location")).toString(); continue; } if (r != 200) return null; InputStream in = c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[32768]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > max) break; } return o.toByteArray(); } finally { c.disconnect(); } }
    } catch (Exception e) { } catch (OutOfMemoryError e) { } return null;
  }

  // ---------------- Warteschlange ----------------
  private static String seite(Series s) { return s.web() ? s.page : Web.BASE + s.id; }
  private boolean offen(String key) { return !datei(key).exists() && System.currentTimeMillis() - fehl.getLong(key, 0) > 3 * 86400000L; }
  private void wunsch(Auftrag a) { if (!offen(a.key) || jetzt != null && jetzt.key.equals(a.key)) return; for (Auftrag x : q) if (x.key.equals(a.key)) return; q.addLast(a); while (q.size() > 60) q.removeFirst(); start(); }
  private void start() { if (ua == null) try { ua = android.webkit.WebSettings.getDefaultUserAgent(act).replace("; wv", "").replaceFirst("Version/[0-9.]+ ", ""); } catch (Throwable e) { ua = ""; } Net.UI.removeCallbacks(takt); Net.UI.postDelayed(takt, 600); }
  /** Darf gerade im Hintergrund gearbeitet werden? */
  private boolean frei() { return act.visible && (act.screen == MainActivity.HOME || act.screen == MainActivity.DETAIL) && act.player == null && (act.scanner == null || act.scanner.closed) && act.scan == null && act.pre == null && (act.kat == null || act.screen == MainActivity.DETAIL && act.kat.sc == null); }
  private final Runnable takt = new Runnable() { public void run() {
    if (jetzt != null) { if (!frei()) halt(); else Net.UI.postDelayed(this, 500); return; } if (!frei()) { if (!q.isEmpty()) Net.UI.postDelayed(this, 2500); return; }
    if (SystemClock.elapsedRealtime() - act.keyAt < 2000) { Net.UI.postDelayed(this, 700); return; } Auftrag a = naechster(); if (a == null) return; jetzt = a; los(a); Net.UI.postDelayed(this, 500); } };
  /** Erst was gerade zu sehen ist, dann der Rest, danach die uebrigen Folgen der offenen Serie. */
  private Auftrag naechster() {
    for (Iterator<Auftrag> i = q.iterator(); i.hasNext();) if (!offen(i.next().key)) i.remove(); Set<String> da = new HashSet<String>(); for (Map.Entry<ImageView,Auftrag> x : sicht.entrySet()) if (x.getKey() != null && x.getKey().isShown()) da.add(x.getValue().key);
    for (Auftrag a : q) if (da.contains(a.key)) { q.remove(a); return a; } Series s = act.screen == MainActivity.DETAIL ? act.cur : null;
    if (s != null) { for (int p = 0; p < 2; p++) for (Ep e : s.eps) if ((p == 0) == (e.season == act.season) && fehlt(s, e) && offen(key(s, e))) { Auftrag a = new Auftrag(); a.s = s; a.e = e; a.key = key(s, e); return a; } return null; } return q.poll();
  }
  /** Sofort alles freigeben (Wiedergabe, Scan oder andere Ansicht); der Auftrag bleibt vorgemerkt. */
  void halt() { Auftrag a = jetzt; if (a == null) return; lauf++; jetzt = null; ende(); q.addFirst(a); Net.UI.removeCallbacks(takt); Net.UI.postDelayed(takt, 3000); }
  private void ende() { if (still != null) { still.stop(); still = null; } if (sc != null) { sc.stop(); sc = null; } Net.UI.removeCallbacks(zuLang); }
  private final Runnable zuLang = () -> { if (jetzt != null) fertig(null, "keine Quelle in 40 s"); };
  private void los(final Auftrag a) { final int my = ++lauf; if (a.e == null) netz.execute(() -> { final Bitmap b = cover(a.s); Net.UI.post(() -> { if (lauf != my) return; if (b != null) fertig(b, "Serienseite"); else ausFolge(a, my); }); });
    else netz.execute(() -> { final Bitmap b = folgenseite(a.s, a.e); Net.UI.post(() -> { if (lauf != my) return; if (b != null) fertig(schnitt(b), "Folgenseite"); else video(a.e, a, my); }); }); }
  private void fertig(Bitmap b, String wie) {
    final Auftrag a = jetzt; if (a == null) return; lauf++; jetzt = null; ende(); Log.i("DiziTV", "Bild " + (a.e == null ? "Cover " + a.s.name : a.s.name + " S" + a.e.season + " F" + a.e.num) + ": " + (b != null ? "fertig, " : "nicht moeglich, ") + wie);
    if (b == null) { fehl.edit().putLong(a.key, System.currentTimeMillis()).apply(); start(); return; } laden.execute(() -> { sichern(b, datei(a.key)); Net.UI.post(() -> { mem.remove("b:" + a.key + true); mem.remove("b:" + a.key + false); for (Map.Entry<ImageView,Auftrag> x : new ArrayList<Map.Entry<ImageView,Auftrag>>(sicht.entrySet())) { ImageView v = x.getKey(); if (v == null || !x.getValue().key.equals(a.key)) continue; boolean ganz = String.valueOf(v.getTag()).endsWith("true"); v.setTag(null); zeige(v, a.s, a.e, ganz); } start(); }); });
  }

  // ---------------- Bilder der Webseite ----------------
  private static final Pattern META = Pattern.compile("<(?:meta|link)\\b[^>]*>", 2), LD = Pattern.compile("<script[^>]+application/ld\\+json[^>]*>(.*?)</script>", 34), IMG = Pattern.compile("<(?:img|video)\\b[^>]*>", 2), NIE = Pattern.compile("logo|favicon|sprite|avatar|placeholder|no-?image|default[-_.]|blank|spacer|pixel|banner-?ad", 2), COVER = Pattern.compile("poster|cover|afis|kapak|serienbild|thumbnail|hero|banner", 2);
  private static String attr(String t, String n) { Matcher m = Pattern.compile("\\b" + n + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))", 2).matcher(t); return !m.find() ? "" : (m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3)).replace("&amp;", "&").trim(); }
  private static String abs(String base, String u) { try { return u.length() == 0 || u.startsWith("data:") ? "" : new URL(new URL(base), u).toString(); } catch (MalformedURLException e) { return ""; } }
  private String html(String u) { byte[] b = holen(u, null, 2 << 20); try { return b == null ? "" : new String(b, "UTF-8"); } catch (UnsupportedEncodingException e) { return ""; } }
  private static String og(String h, String base) { String tw = ""; Matcher m = META.matcher(h); while (m.find()) { String t = m.group(), p = attr(t, "property") + attr(t, "name"); if (p.equalsIgnoreCase("og:image") || p.equalsIgnoreCase("og:image:url") || p.equalsIgnoreCase("og:image:secure_url")) { String u = abs(base, attr(t, "content")); if (u.length() > 0) return u; } else if (tw.length() == 0 && (p.equalsIgnoreCase("twitter:image") || attr(t, "rel").equalsIgnoreCase("image_src"))) tw = abs(base, attr(t, "content") + attr(t, "href")); } return tw; }
  /** Bilder aus den strukturierten Seitendaten; Serien zuerst. */
  private static void ld(Object o, String base, Map<String,Integer> r, int tief) throws JSONException {
    if (tief > 7) return; if (o instanceof JSONArray) { JSONArray a = (JSONArray) o; for (int i = 0; i < a.length() && i < 60; i++) ld(a.get(i), base, r, tief + 1); return; } if (!(o instanceof JSONObject)) return; JSONObject j = (JSONObject) o; String t = j.optString("@type");
    int p = t.contains("TVSeries") || t.contains("CreativeWorkSeries") ? 110 : t.contains("TVSeason") ? 95 : t.contains("Movie") || t.contains("VideoObject") || t.contains("TVEpisode") ? 60 : 0; if (p > 0) for (String k : new String[]{"image", "thumbnailUrl"}) { Object x = j.opt(k); if (x instanceof JSONArray && ((JSONArray) x).length() > 0) x = ((JSONArray) x).get(0); String u = x instanceof JSONObject ? ((JSONObject) x).optString("url", ((JSONObject) x).optString("contentUrl")) : x instanceof String ? (String) x : ""; punkt(r, abs(base, u), p); } for (Iterator<String> i = j.keys(); i.hasNext();) ld(j.get(i.next()), base, r, tief + 1);
  }
  private static void punkt(Map<String,Integer> r, String u, int p) { if (u.length() == 0 || u.length() > 2000) return; if (NIE.matcher(u.substring(u.lastIndexOf('/') + 1)).find()) p -= 100; Integer o = r.get(u); if (p > 0 && (o == null || p > o)) r.put(u, p); }
  private Bitmap cover(Series s) {
    String base = seite(s), h = html(base); if (h.length() == 0) return null; Map<String,Integer> r = new LinkedHashMap<String,Integer>(); Matcher m = LD.matcher(h); while (m.find()) try { ld(new JSONTokener(m.group(1).trim()).nextValue(), base, r, 0); } catch (Exception e) { }
    String g = og(h, base); if (g.length() > 0) { String start = base.replaceFirst("^(https?://[^/]+).*$", "$1/"); if (!start.equals(base) && !g.equals(og(html(start), start))) punkt(r, g, 85); }
    String name = s.name.toLowerCase(Locale.ROOT); m = IMG.matcher(h); int n = 0; while (m.find() && n++ < 400) { String t = m.group(), u = ""; if (t.regionMatches(true, 1, "video", 0, 5)) { punkt(r, abs(base, attr(t, "poster")), 65); continue; } for (String k : new String[]{"data-src", "data-lazy-src", "data-original", "data-lazy", "src"}) if (u.length() == 0) u = abs(base, attr(t, k)); String alt = (attr(t, "alt") + " " + attr(t, "title")).toLowerCase(Locale.ROOT); boolean c = COVER.matcher(attr(t, "class") + " " + attr(t, "id")).find(), a = name.length() > 2 && alt.contains(name); if (c || a) punkt(r, u, (c ? 45 : 20) + (a ? 45 : 0)); }
    List<Map.Entry<String,Integer>> l = new ArrayList<Map.Entry<String,Integer>>(r.entrySet()); Collections.sort(l, (a, b) -> b.getValue() - a.getValue()); for (int i = 0; i < l.size() && i < 6; i++) { byte[] d = holen(l.get(i).getKey(), base, 6 << 20); Bitmap b = d == null ? null : bild(d, 640); if (b != null && b.getWidth() >= 150 && b.getHeight() >= 85 && b.getWidth() < b.getHeight() * 3.4f && b.getHeight() < b.getWidth() * 2.2f && Standbild.guete(b) > 0) return b; } return null;
  }
  /** Eigenes Bild auf der Folgenseite. Geben zwei Folgen dasselbe an, ist es kein Folgenbild. */
  private Bitmap folgenseite(Series s, Ep e) {
    if (!e.page.startsWith("http") || e.click.length() > 0 || e.page.equals(s.page) || "".equals(gleich.get(s.id))) return null; String g = og(html(e.page), e.page); if (g.length() == 0 || g.equals(s.img) || NIE.matcher(g.substring(g.lastIndexOf('/') + 1)).find()) return null;
    if (!gleich.containsKey(s.id)) for (Ep x : s.eps) if (x != e && !x.page.equals(e.page) && x.page.startsWith("http")) { gleich.put(s.id, og(html(x.page), x.page).equals(g) ? "" : "eigen"); break; } if (!"eigen".equals(gleich.get(s.id))) return null; byte[] d = holen(g, e.page, 6 << 20); Bitmap b = d == null ? null : bild(d, 480); return b != null && b.getWidth() >= 150 && b.getWidth() > b.getHeight() && Standbild.guete(b) > 0 ? b : null;
  }
  static Bitmap schnitt(Bitmap b) { int w = b.getWidth(), h = b.getHeight(), z = Math.min(w, h * 16 / 9), y = Math.min(h, w * 9 / 16); return Bitmap.createScaledBitmap(Bitmap.createBitmap(b, (w - z) / 2, (h - y) / 2, Math.max(1, z), Math.max(1, y)), 480, 270, true); }

  // ---------------- Standbild aus dem Video ----------------
  private void ausFolge(final Auftrag a, final int my) { laden.execute(() -> { Bitmap b = null; for (Ep e : a.s.eps) if ((b = datei(key(a.s, e), 480)) != null) break; if (b == null) for (int i = 0; i < a.s.eps.size() && i < 3 && b == null; i++) { Ep e = a.s.eps.get(i); if (!fehlt(a.s, e)) b = lade(e.img, e.page); } if (b == null && !a.s.eps.isEmpty()) b = folgenseite(a.s, a.s.eps.get(0)); final Bitmap x = b; Net.UI.post(() -> { if (lauf != my) return; if (x != null) fertig(x, "Folgenbild"); else if (a.s.eps.isEmpty()) fertig(null, "keine Folgen"); else video(a.s.eps.get(0), a, my); }); }); }
  /** Quelle suchen wie beim Abspielen, aber ohne Ton und ohne etwas an der Folge zu aendern. */
  private void video(final Ep e, final Auftrag a, final int my) {
    Net.UI.removeCallbacks(zuLang); Net.UI.postDelayed(zuLang, 40000); if (e.page.length() == 0) { String[] c = act.store.stream(e); if (c == null) { fertig(null, "keine Videoadresse bekannt"); return; } stand(c[0], Hls.kind(c[0]) == 1 ? Probe.HLS : Probe.FILE, Web.headers(c[0], c[1]), my); return; }
    if (a.s.pick.startsWith("Webseiten-Player")) { fertig(null, "laeuft nur im Player der Webseite"); return; }
    final Scanner n = new Scanner(act, act.webHost, e.page, act.blockAds(), null); sc = n; n.quick = true; n.nurBild = true; if (a.s.pick.length() > 0) n.want = a.s.pick; n.lost = () -> { if (lauf == my) fertig(null, "gewaehlte Quelle fehlt"); }; n.web2 = () -> { if (lauf == my) fertig(null, "keine direkte Quelle"); }; n.eps = new Folgen(n, false, e, () -> { }, null);
    n.hit = x -> { if (lauf != my) return; final Ep t = new Ep(); Player.keep(n, x, t); n.hush(true); Net.UI.removeCallbacks(zuLang); stand(t.src, t.kind, Scanner.headers(t), my); }; n.start();
  }
  private void stand(String u, int kind, Map<String,String> h, final int my) { still = new Standbild(act, u, kind, h, (b, wie) -> { if (lauf != my) return; fertig(b == null ? null : schnitt(b), wie); }); }
  /** Beim Anschauen nebenbei: fehlt dieser Folge das Bild, das laufende Bild einmal kopieren. Greift nicht in die Wiedergabe ein. */
  private String versucht = ""; void beimSchauen(Player p) {
    if (Build.VERSION.SDK_INT < 24 || p.test || !p.prepared || p.picAt == 0 || p.s.video() || p.s.kachel || p.video == null || !p.video.isPlaying()) return; final Series s = p.s; final Ep e = p.ep(); final String k = key(s, e); int d = p.video.getDuration(), t = p.video.getCurrentPosition(); if (!fehlt(s, e) || d < 60000 || t < d / 12 || versucht.equals(k + t / 60000) || datei(k).exists()) return; if (!(p.video instanceof Vid) && (Build.VERSION.SDK_INT < 26 || p.over.getVisibility() == View.VISIBLE || p.top.getVisibility() == View.VISIBLE || p.load.getVisibility() == View.VISIBLE)) return; versucht = k + t / 60000;
    final View v = p.video instanceof Vid ? flaeche(p.video) : p.video; if (v == null || v.getWidth() == 0) return;
    final Bitmap b = Bitmap.createBitmap(480, Math.max(2, 480 * v.getHeight() / v.getWidth()), Bitmap.Config.ARGB_8888); PixelCopy.OnPixelCopyFinishedListener da = r -> { if (r == PixelCopy.SUCCESS) laden.execute(() -> { if (Standbild.guete(b) > 0 && sichern(schnitt(b), datei(k))) { mem.remove("b:" + k + true); mem.remove("b:" + k + false); Log.i("DiziTV", "Bild " + s.name + " S" + e.season + " F" + e.num + ": fertig, beim Anschauen"); } }); };
    try { if (v instanceof SurfaceView) PixelCopy.request((SurfaceView) v, b, da, Net.UI); else { int[] o = new int[2]; v.getLocationInWindow(o); PixelCopy.request(act.getWindow(), new Rect(o[0], o[1], o[0] + v.getWidth(), o[1] + v.getHeight()), b, da, Net.UI); } } catch (RuntimeException x) { }
  }
  private static SurfaceView flaeche(View v) { if (v instanceof SurfaceView) return (SurfaceView) v; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { SurfaceView s = flaeche(((ViewGroup) v).getChildAt(i)); if (s != null) return s; } return null; }

  // ---------------- Pflege ----------------
  /** "Folgen aktualisieren": fruehere Fehlversuche vergessen, damit neu gesucht wird. */
  void neu(Series s) { SharedPreferences.Editor x = fehl.edit(); x.remove(key(s, null)); for (Ep e : s.eps) x.remove(key(s, e)); x.apply(); tot.clear(); gleich.remove(s.id); }
  /** Neu eingelesene Liste ohne Bilder: schon bekannte Bilder nicht verlieren. */
  static void behalten(Series n, Series o) { if (n.img.length() == 0) n.img = o.img; Map<String,Ep> k = new HashMap<String,Ep>(); for (Ep e : o.eps) k.put(e.url, e); for (Ep e : n.eps) { Ep x = k.get(e.url); if (x != null && x != e && (e.img.length() == 0 || e.leer) && !fehlt(o, x)) { e.img = x.img; e.leer = false; } } }
  void weg(Series s) { List<File> l = new ArrayList<File>(); l.add(datei(key(s, null))); for (Ep e : s.eps) l.add(datei(key(s, e))); laden.execute(() -> { for (File f : l) f.delete(); }); neu(s); }
  void stop() { lauf++; jetzt = null; q.clear(); ende(); Net.UI.removeCallbacks(takt); laden.shutdown(); netz.shutdown(); }
}
