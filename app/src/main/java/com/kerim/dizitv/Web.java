package com.kerim.dizitv;
import android.app.Activity; import android.net.Uri; import android.os.*; import android.view.*; import android.webkit.*; import android.widget.FrameLayout;
import java.util.*; import org.json.*;

/** Unsichtbare Seite hinter der Oberflaeche: liest Folgenlisten und findet die Videoadresse. */
class Web {
  interface ScanCb { void progress(int n); void done(Series s); void error(String msg); }
  interface PlayCb { void step(String t); void ready(String url, Map<String,String> headers); void error(String msg, String detail); }
  static final String BASE = "https://www.kanald.com.tr/";
  final Host host; boolean open; String diag = ""; final Activity act; WebView web; volatile String ua = ""; volatile boolean dead; String pageError;
  final Set<String> hosts = Collections.synchronizedSet(new TreeSet<String>()); final Set<String> seen = new HashSet<String>(); final LinkedList<String> queue = new LinkedList<String>();
  PlayCb play; ScanCb scan; Ep ep; boolean checking, drm; int tries; final List<String> notes = new ArrayList<String>(); long t0;
  int attempt, loads, taps, found, consents; boolean running;
  Series s; int season, seasons, page, polls, last, before;

  Web(Activity a, Host h) { act = a; host = h; }
  /** Versuch 1: Fenstergroesse der Test-App (halber Bildschirm). Versuch 2 oder sichtbare Seite: ganzer Bildschirm. */
  FrameLayout.LayoutParams size() {
    android.util.DisplayMetrics m = act.getResources().getDisplayMetrics(); int w = Math.max(m.widthPixels, m.heightPixels), h = Math.min(m.widthPixels, m.heightPixels);
    if (open || attempt == 2) return new FrameLayout.LayoutParams(-1, -1); return new FrameLayout.LayoutParams((w - Ui.dp(84)) / 2, h - Ui.dp(48));
  }
  /** Geraeteton waehrend des Ladens aus, ohne in die Seite einzugreifen. */
  static void quiet(Activity a, boolean on) {
    android.content.SharedPreferences p = a.getSharedPreferences("dizi", 0); boolean mine = p.getBoolean("quiet", false);
    try { android.media.AudioManager m = (android.media.AudioManager) a.getSystemService(android.content.Context.AUDIO_SERVICE);
      if (on && !mine && !m.isStreamMute(3)) { p.edit().putBoolean("quiet", true).commit(); m.adjustStreamVolume(3, -100, 0); } else if (!on && mine) { m.adjustStreamVolume(3, 100, 0); p.edit().putBoolean("quiet", false).commit(); } } catch (Exception e) { }
  }
  void later(final Runnable r, long ms) { Net.UI.postDelayed(new Runnable() { public void run() { if (!dead) r.run(); } }, ms); }
  boolean create() {
    try { web = new WebView(act); } catch (Throwable e) { return false; }
    web.setFocusable(false); web.setFocusableInTouchMode(false); web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); host.addView(web, size());
    WebSettings w = web.getSettings(); w.setJavaScriptEnabled(true); w.setDomStorageEnabled(true); w.setMediaPlaybackRequiresUserGesture(false); w.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE); w.setUseWideViewPort(true); w.setLoadWithOverviewMode(true);
    ua = w.getUserAgentString().replace("; wv", "").replaceFirst("Version/[0-9.]+ ", ""); w.setUserAgentString(ua);
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onJsAlert(WebView v, String u, String m, JsResult r) { r.cancel(); return true; }
      @Override public boolean onJsConfirm(WebView v, String u, String m, JsResult r) { r.cancel(); return true; } });
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) {
        final WebView from = v; final String u = q.getUrl().toString(); String h = q.getUrl().getHost(); if (h != null) hosts.add(h);
        if (Hls.kind(u) != 0) Net.UI.post(new Runnable() { public void run() { if (!dead && play != null && from == web) found(u); } }); return null; }
      @Override public boolean shouldOverrideUrlLoading(WebView v, String u) { String h = Uri.parse(u).getHost(); return h == null || !(h.equals("kanald.com.tr") || h.endsWith(".kanald.com.tr")); }
      @Override public void onReceivedError(WebView v, WebResourceRequest q, WebResourceError e) { if (q.isForMainFrame()) pageError = String.valueOf(e.getDescription()); }
      @Override public void onReceivedHttpError(WebView v, WebResourceRequest q, WebResourceResponse e) { if (q.isForMainFrame()) pageError = "HTTP " + e.getStatusCode(); }
    });
    return true;
  }
  void close() { dead = true; drop(); host.show(false); if (play != null) quiet(act, false); }
  void drop() { if (web == null) return; WebView w = web; web = null; w.stopLoading(); w.loadUrl("about:blank"); host.removeView(w); w.destroy(); }
  static JSONObject parse(String v) { try { return new JSONObject((String) new JSONTokener(v).nextValue()); } catch (Exception e) { return new JSONObject(); } }

  // ---------------- Folgen einlesen ----------------
  void scan(String slug, ScanCb cb) {
    scan = cb; s = new Series(); s.id = slug; if (!create()) { cb.error("WebView fehlt auf diesem Ger\u00e4t"); return; }
    web.getSettings().setBlockNetworkImage(true); season = 0; page = 1; load();
  }
  void load() { final int my = ++loads; later(new Runnable() { public void run() { if (loads == my && web != null) { loads++; scan.error("Die Seite antwortet nicht" + (pageError != null ? " (" + pageError + ")" : "")); } } }, 45000); polls = 0; last = -1; before = s.eps.size(); pageError = null;
    String q = season == 0 ? "" : "?page=" + page + "&activeSeasonNumber=" + season; web.loadUrl(BASE + s.id + "/bolumler" + q);
    later(new Runnable() { public void run() { read(); } }, 1200); }
  void read() {
    final String want = season == 0 ? "/" + s.id + "/" : "page=" + page + "&activeSeasonNumber=" + season;
    web.evaluateJavascript(Js.LIST.replace("__P__", "" + page).replace("__S__", s.id), new ValueCallback<String>() { public void onReceiveValue(String v) {
      if (dead) return; JSONObject o = parse(v); JSONArray e = o.optJSONArray("e"); int n = e == null ? 0 : e.length();
      String at = o.optString("l"); boolean loaded = "complete".equals(o.optString("r")) || "interactive".equals(o.optString("r"));
      boolean stable = loaded && at.contains(want) && n > 0 && n == last; last = n; polls++;
      if (pageError != null && n == 0) { scan.error("Seite l\u00e4dt nicht (" + pageError + ")"); return; }
      if (!stable && polls < 45) { later(new Runnable() { public void run() { read(); } }, 700); return; }
      if (!at.contains(want)) { scan.error("Die Seite l\u00e4dt zu langsam"); return; }
      if (season == 0) { seasons = Math.max(1, o.optInt("s")); if (o.optString("g").startsWith("http")) s.img = o.optString("g"); if (n == 0) { scan.error("Auf dieser Seite wurden keine Folgen gefunden"); return; } season = 1; page = 1; load(); return; }
      for (int i = 0; i < n; i++) { JSONObject x = e.optJSONObject(i); Ep p = new Ep(); p.url = x.optString("u"); p.title = x.optString("x"); p.dur = x.optString("t"); p.img = x.optString("i"); p.season = season; p.num = Store.number(p.title);
        if (p.num > 0 && !Store.clip(p.title) && s.index(p.url) < 0) s.eps.add(p); }
      scan.progress(s.eps.size());
      if (o.optBoolean("n") && page < 30 && s.eps.size() > before) { page++; load(); return; }
      if (season < seasons) { season++; page = 1; load(); return; }
      if (s.eps.isEmpty()) { scan.error("Auf dieser Seite wurden keine Folgen gefunden"); return; }
      loads++; Store.finish(s); if (s.img.length() == 0) s.img = s.eps.get(0).img; Series r = s; ScanCb c = scan; close(); c.done(r);
    } });
  }

  // ---------------- Video finden ----------------
  void resolve(Ep e, PlayCb cb) { play = cb; ep = e; t0 = SystemClock.elapsedRealtime(); begin(); }
  /** Eine schon laufende Suche (Vorbereitung auf der Serienseite) uebernehmen. */
  void adopt(PlayCb cb) { play = cb; cb.step(lastStep); }
  String lastStep = ""; void step(String t) { if (!t.equals(lastStep)) android.util.Log.i("DiziTV", t + " [" + state() + ", " + diag + "] " + (SystemClock.elapsedRealtime() - t0) + " ms"); lastStep = t; play.step(t); }
  /** Folgenseite laden und den Abspielknopf des Players druecken. Laeuft unabhaengig von der Seite. */
  void begin() {
    attempt++; final int my = attempt; tries = taps = found = answers = consents = 0; playerSeen = running = asking = false; pageError = null; seen.clear(); queue.clear(); drop(); quiet(act, true); host.show(open);
    if (!create()) { PlayCb c = play; close(); c.error("WebView fehlt auf diesem Ger\u00e4t", ""); return; }
    step(attempt == 1 ? "Seite wird ge\u00f6ffnet" : "Zweiter Versuch: Seite wird ge\u00f6ffnet"); web.getSettings().setBlockNetworkImage(attempt == 1 && !open); web.loadUrl(ep.url);
    later(new Runnable() { public void run() { if (attempt == my) { poll(my); } } }, 400);
    later(new Runnable() { public void run() { expire(my); } }, open ? 240000 : 60000);
  }
  String state() { return "Seite " + (answers > 0 ? "ok" : "antwortet nicht") + ", Player " + (playerSeen ? running ? "l\u00e4uft" : "da" : "fehlt") + ", " + taps + " Klicks, " + found + " Adressen" + (consents > 0 ? ", Einwilligung erteilt" : ""); }
  void expire(final int my) { if (attempt != my) return; if (checking) { later(new Runnable() { public void run() { expire(my); } }, 3000); return; } notes.add("Versuch " + my + ": " + state() + " (" + diag + ")"); if (my == 1 && !open) begin(); else fail(); }
  int answers; boolean playerSeen, asking; long askedAt;
  void poll(final int my) {
    if (attempt != my || web == null) return; final boolean mayTap = ++tries % 14 == 0; later(new Runnable() { public void run() { poll(my); } }, tries < 60 ? 400 : 1000); if (asking && SystemClock.elapsedRealtime() - askedAt < 3000) return; asking = true; askedAt = SystemClock.elapsedRealtime();
    if (!open) consent(my);
    web.evaluateJavascript(Js.PLAY.replace("__N__", "" + tries), new ValueCallback<String>() { public void onReceiveValue(String v) {
      if (dead || attempt != my || web == null) return; asking = false; answers++; JSONObject o = parse(v); if (o.has("d")) diag = o.optString("d"); if (o.optInt("f") == 0 && !open && consents == 0 && tries > 25 && tries % 10 == 0) wipe(); if (o.optInt("f") == 1) playerSeen = true; running = o.optBoolean("run"); String src = o.optString("src"); if (src.startsWith("http") && Hls.kind(src) != 0) found(src);
      if (o.optBoolean("c")) taps++; else if (!dead && web != null && mayTap && o.optBoolean("tap") && !checking) { taps++; tap((float) o.optDouble("x"), (float) o.optDouble("y")); }
      if (!dead && !checking) step("Video wird gesucht");
    } });
  }
  /** Beantwortet die Einwilligungsabfrage der Seite mit "Izin ver" - vom Nutzer ausdruecklich so gewuenscht (25.12.2026). */
  void consent(final int my) {
    web.evaluateJavascript(Js.CONSENT, new ValueCallback<String>() { public void onReceiveValue(String v) {
      if (dead || attempt != my || web == null || !parse(v).optBoolean("k")) return; if (++consents > 1) return;
      later(new Runnable() { public void run() { if (attempt == my && web != null && !playerSeen && !checking) web.loadUrl(ep.url); } }, 5000);
    } });
  }
  /** Kurzes Wischen wie von Hand: manche Seiten laden den Player erst nach der ersten Bewegung. */
  void wipe() { long t = SystemClock.uptimeMillis(); float x = web.getWidth() * 0.5f, y = web.getHeight() * 0.7f; int d = tries % 20 == 0 ? 1 : -1;
    for (int i = 0; i <= 6; i++) { MotionEvent m = MotionEvent.obtain(t, t + i * 20, i == 0 ? MotionEvent.ACTION_DOWN : i == 6 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE, x, y + d * Math.min(i, 5) * web.getHeight() * 0.08f, 0); m.setSource(InputDevice.SOURCE_TOUCHSCREEN); web.dispatchTouchEvent(m); m.recycle(); } }
  void tap(float fx, float fy) { long t = SystemClock.uptimeMillis(); int[] a = {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP};
    for (int i = 0; i < 2; i++) { MotionEvent m = MotionEvent.obtain(t, t + i * 60, a[i], fx * web.getWidth(), fy * web.getHeight(), 0); m.setSource(InputDevice.SOURCE_TOUCHSCREEN); web.dispatchTouchEvent(m); m.recycle(); } }
  void found(String u) {
    if (!seen.add(u)) return; found++; int k = Hls.kind(u); if (k == 4) { drm = true; return; } if (k == 3) { note(u, "DASH"); return; }
    if (k == 1) { int at = 0; while (at < queue.size() && Hls.kind(queue.get(at)) == 1) at++; queue.add(at, u); } else queue.add(u); next();
  }
  void note(String u, String t) { Uri x = Uri.parse(u); String p = String.valueOf(x.getPath()); if (p.length() > 40) p = "\u2026" + p.substring(p.length() - 40); if (notes.size() < 8) notes.add(t + ": " + x.getHost() + p); }
  static Map<String,String> headers(String u, String ua) { Map<String,String> h = new HashMap<String,String>(); h.put("User-Agent", ua); h.put("Referer", BASE); h.put("Origin", "https://www.kanald.com.tr"); String c = CookieManager.getInstance().getCookie(u); if (c != null) h.put("Cookie", c); return h; }
  static boolean fits(double sec, int expected) { return expected > 600 ? sec > expected * 0.6 : sec > 1200; }
  void next() {
    if (checking || queue.isEmpty() || dead) return; final String u = queue.removeFirst(); final Map<String,String> h = headers(u, ua); checking = true; step("Video wird gepr\u00fcft");
    Net.CHECK.execute(new Runnable() { public void run() {
      final boolean mp4 = Hls.kind(u) == 2; final Hls r = mp4 ? null : Hls.check(u, h); final double d = mp4 ? length(u, h) : r.seconds;
      Net.UI.post(new Runnable() { public void run() { if (dead) return; checking = false; if (r != null && r.drm) drm = true;
        if ((mp4 || r.ok && !r.live) && fits(d, ep.secs())) { PlayCb c = play; close(); c.ready(u, h); return; }
        note(u, r != null && r.drm ? "DRM" : r != null && r.note.length() > 0 ? r.note : (int) d + " s"); next(); } });
    } });
  }
  static double length(String u, Map<String,String> h) { android.media.MediaMetadataRetriever m = new android.media.MediaMetadataRetriever(); try { m.setDataSource(u, h); return Double.parseDouble(m.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)) / 1000; } catch (Throwable e) { return 0; } finally { try { m.release(); } catch (Throwable e) { } } }
  void fail() { StringBuilder b = new StringBuilder(); for (String n : notes) b.append(n).append('\n'); String hs; synchronized (hosts) { hs = hosts.toString(); } if (hs.length() > 350) hs = hs.substring(0, 350) + "\u2026"; b.append(hs);
    String m = pageError != null ? "Die Seite l\u00e4dt nicht (" + pageError + ")" : drm ? "Diese Folge ist kopiergesch\u00fctzt (DRM)" : "Kein Video gefunden"; PlayCb c = play; close(); c.error(m, b.toString()); }
}
