package com.kerim.dizitv;
import android.app.Activity; import android.graphics.*; import android.media.MediaMetadataRetriever; import android.net.Uri; import android.net.http.SslError; import android.os.*; import android.view.*; import android.webkit.*; import android.widget.FrameLayout;
import androidx.webkit.*; import java.util.*; import java.util.concurrent.*; import org.json.*;
/**
 * Universeller Videoscanner fuer beliebige Webseiten. Entscheidet nur nach technischer Erreichbarkeit:
 * keine Liste erlaubter oder gesperrter Domains, keine Filter nach Anbieter, Kategorie, Dauer, Groesse oder Aufloesung.
 * Getrennt von der Kanal-D-Serienlogik (Web, Hls).
 */
class Scanner {
  interface Cb { void changed(); }
  interface Ask { void open(String url, Runnable yes); }
  private static final ExecutorService CHECK = Executors.newFixedThreadPool(4), META = Executors.newFixedThreadPool(2);
  final Activity act; final Host host; final String page; Cb cb; WebView web; volatile String ua = ""; boolean open, closed, messages; String title = "", img = "", pageError = "", drmSystem = ""; boolean encrypted, mse; int parts, over; final java.util.concurrent.atomic.AtomicInteger ads = new java.util.concurrent.atomic.AtomicInteger(); int popups; final boolean block; Ask ask; Series forS; Ep forE; Folgen eps; volatile String now; private boolean loaded; private String allowed = ""; final Set<String> frames = new LinkedHashSet<String>(); final LinkedHashMap<String,Probe.Src> all = new LinkedHashMap<String,Probe.Src>(); final long t0 = SystemClock.elapsedRealtime(); private boolean pending; Cursor cursor;
  Scanner(Activity a, Host h, String url, boolean blockAds, Cb c) { act = a; host = h; page = url; now = url; block = blockAds; cb = c; }

  void start() {
    try { web = new WebView(act); } catch (Throwable e) { pageError = "WebView fehlt auf diesem Ger\u00e4t"; changed(); return; }
    WebSettings w = web.getSettings(); w.setJavaScriptEnabled(true); w.setDomStorageEnabled(true); w.setMediaPlaybackRequiresUserGesture(false); w.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW); w.setUseWideViewPort(true); w.setLoadWithOverviewMode(true); w.setSupportMultipleWindows(block); w.setJavaScriptCanOpenWindowsAutomatically(false);
    ua = w.getUserAgentString().replace("; wv", "").replaceFirst("Version/[0-9.]+ ", ""); w.setUserAgentString(ua); CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
    messages = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER); boolean early = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT); Set<String> every = Collections.singleton("*");
    if (messages) WebViewCompat.addWebMessageListener(web, "dzv", every, (v, m, origin, main, reply) -> { if (v == web) try { JSONObject o = new JSONObject(String.valueOf(m.getData())); if (o.optString("t").equals("eps")) { if (eps != null) eps.report(o, reply); } else report(o); } catch (JSONException e) { } });
    final String clean = block ? Js.CLEAN.replace("__CSS__", JSONObject.quote(Blocker.css(page))) : ""; if (early) { WebViewCompat.addDocumentStartJavaScript(web, Js.SCAN, every); WebViewCompat.addDocumentStartJavaScript(web, Js.EPS, every); if (block) WebViewCompat.addDocumentStartJavaScript(web, clean, every); }
    web.setWebChromeClient(new WebChromeClient() {
      /** Neue Fenster (nur bei eingeschaltetem Werbeblocker): Adresse erst ansehen, dann entscheiden. */
      @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message m) { if (v != web) return false; final WebView t = new WebView(act); final boolean[] done = {false}; t.setWebViewClient(new WebViewClient() { private void got(String u) { if (done[0] || u == null || u.startsWith("about:")) return; done[0] = true; Net.UI.post(() -> { t.stopLoading(); t.destroy(); }); window(u); } @Override public boolean shouldOverrideUrlLoading(WebView x, WebResourceRequest q) { got(q.getUrl().toString()); return true; } @Override public void onPageStarted(WebView x, String u, Bitmap f) { got(u); } }); ((WebView.WebViewTransport) m.obj).setWebView(t); m.sendToTarget(); return true; }
      @Override public boolean onJsAlert(WebView v, String u, String m, JsResult r) { if (open) return false; r.cancel(); return true; } @Override public boolean onJsConfirm(WebView v, String u, String m, JsResult r) { if (open) return false; r.cancel(); return true; } });
    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageStarted(WebView v, String u, Bitmap f) { if (v != web) return; now = u; if (eps != null) eps.moved(); if (!early) { v.evaluateJavascript(Js.SCAN, null); v.evaluateJavascript(Js.EPS, null); if (block) v.evaluateJavascript(clean, null); } }
      @Override public void onPageFinished(WebView v, String u) { if (v == web) { loaded = true; v.evaluateJavascript(Js.SCAN, null); v.evaluateJavascript(Js.EPS, null); } }
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) { return request(q); }
      // Alle Webadressen sind erlaubt, auch auf andere Domains. Nur App-Links (intent:, market: ...) kann eine WebView technisch nicht laden.
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) { String s = String.valueOf(q.getUrl().getScheme()).toLowerCase(Locale.ROOT); if (!(s.equals("http") || s.equals("https") || s.equals("about") || s.equals("data") || s.equals("blob"))) return true; return block && q.isForMainFrame() && leave(q.getUrl().toString()); }
      @Override public void onReceivedError(WebView v, WebResourceRequest q, WebResourceError e) { if (q.isForMainFrame()) { pageError = "Seite l\u00e4dt nicht: " + e.getDescription(); changed(); } }
      @Override public void onReceivedHttpError(WebView v, WebResourceRequest q, WebResourceResponse r) { if (q.isForMainFrame()) { pageError = "Seite: " + Probe.http(r.getStatusCode()); changed(); } }
      @Override public void onReceivedSslError(WebView v, SslErrorHandler x, SslError e) { x.cancel(); pageError = "Unsichere Verbindung: Das Zertifikat der Seite ist ung\u00fcltig"; changed(); }
      @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { if (v == web) { pageError = "Die Seite braucht zu viel Speicher f\u00fcr dieses Ger\u00e4t"; stop(); changed(); } return true; }
    });
    if (Build.VERSION.SDK_INT >= 24) ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() { @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest q) { return request(q); } });
    Web.quiet(act, true); show(false); web.loadUrl(page); if (!messages) poll();
  }
  /** Seite sichtbar machen (mit Zeiger fuer die Fernbedienung) oder unsichtbar weiterlaufen lassen. */
  void show(boolean on) {
    if (web == null) return; open = on; host.show(on); if (web.getParent() != null) host.removeView(web); if (cursor != null) { host.removeView(cursor); cursor = null; }
    android.util.DisplayMetrics m = act.getResources().getDisplayMetrics(); int w = Math.max(m.widthPixels, m.heightPixels), h = Math.min(m.widthPixels, m.heightPixels);
    host.addView(web, on ? new FrameLayout.LayoutParams(-1, -1) : new FrameLayout.LayoutParams((w - Ui.dp(84)) / 2, h - Ui.dp(48))); web.setFocusable(on); web.setFocusableInTouchMode(on); Web.quiet(act, !on);
    if (on) { web.evaluateJavascript("window.__dzoff=1", null); cursor = new Cursor(act); host.addView(cursor, -1, -1); web.requestFocus(); }
  }
  /** Fuer sehr alte WebViews ohne Nachrichtenkanal: nur das Hauptdokument, dazu wie immer alle Netzwerkanfragen. */
  private void poll() { Net.UI.postDelayed(() -> { if (web == null) return; web.evaluateJavascript("(function(){var q=window.__dzq||[];window.__dzq&&(window.__dzq.length=0);return JSON.stringify(q);})()", v -> { try { JSONArray a = new JSONArray((String) new JSONTokener(v).nextValue()); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (o.optString("t").equals("eps")) { if (eps != null) eps.report(o, null); } else report(o); } } catch (Exception e) { } }); poll(); }, 1000); }
  /** Seite beenden, Liste behalten. */
  void stop() { if (closed) return; closed = true; open = false; if (eps != null) eps.stop(); host.show(false); if (cursor != null) { host.removeView(cursor); cursor = null; } if (web != null) { WebView w = web; web = null; w.stopLoading(); host.removeView(w); w.destroy(); } Web.quiet(act, false); }

  /** Hauptseite soll wechseln. true = nicht wechseln. Umleitungen beim ersten Laden und Wechsel innerhalb derselben Webseite sind frei. */
  private boolean leave(String u) {
    if (!loaded || u.equals(allowed) || Blocker.site(Blocker.host(u)).equals(Blocker.site(Blocker.host(now)))) return false; popup(u); return true;
  }
  /** Neues Fenster: gleiche Webseite direkt laden, sonst wie ein Seitenwechsel behandeln. */
  private void window(String u) { if (web == null || !u.startsWith("http")) return; if (Blocker.site(Blocker.host(u)).equals(Blocker.site(Blocker.host(now))) && !Blocker.ad(u, now, true)) { web.loadUrl(u); return; } popup(u); }
  private void popup(String u) {
    final boolean ad = Blocker.ad(u, now, true); if (!ad && !open && eps != null && eps.mayLeave()) { android.util.Log.i("DiziTV", "Folge fuehrt zu: " + u); Net.UI.post(() -> { if (web != null) { allowed = u; web.loadUrl(u); } }); return; } android.util.Log.i("DiziTV", (ad ? "Werbefenster blockiert: " : open ? "Nachfrage: " : "Seitenwechsel im Hintergrund verhindert: ") + u); if (ad || !open || ask == null) { popups++; changed(); return; }
    Net.UI.post(() -> { if (open) ask.open(u, () -> { if (web != null) { allowed = u; web.loadUrl(u); } }); });
  }
  private WebResourceResponse request(WebResourceRequest q) {
    final String u = q.getUrl().toString(); if (!u.startsWith("http")) return null; final boolean ad = block && !q.isForMainFrame() && Blocker.ad(u, now); if (ad && Probe.kind(u, "") == Probe.UNKNOWN) { if (ads.incrementAndGet() <= 5) android.util.Log.i("DiziTV", "Werbung blockiert: " + u); Net.UI.post(this::changed); return new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0])); } Map<String,String> h = q.getRequestHeaders(); String ref = "", range = null; if (h != null) for (Map.Entry<String,String> e : h.entrySet()) { if (e.getKey().equalsIgnoreCase("Referer")) ref = e.getValue(); if (e.getKey().equalsIgnoreCase("Range")) range = e.getValue(); }
    final String r = ref; final boolean ranged = range != null; Net.UI.post(() -> { if (web == null) return; if (Probe.part(u, "")) { parts++; changed(); return; } int k = Probe.kind(u, ""); String l = u.toLowerCase(Locale.ROOT); if (k != Probe.UNKNOWN || ranged || l.contains("m3u8") || l.contains(".mpd")) add(u, "", "Netzwerk", r, "", 0, 0, 0); }); return null;
  }
  private void report(JSONObject o) {
    if (web == null) return; String t = o.optString("t"), u = o.optString("u"), m = o.optString("m"), f = o.optString("f");
    if (t.equals("page")) { title = m; img = o.optString("p"); changed(); } else if (t.equals("frame")) { if (u.startsWith("http") && frames.add(u)) changed(); } else if (t.equals("over")) { over++; android.util.Log.i("DiziTV", "Unsichtbare Werbeflaeche entfernt"); changed(); } else if (t.equals("enc")) { encrypted = true; changed(); } else if (t.equals("mse")) { mse = true; for (Probe.Src s : all.values()) if (s.kind == Probe.BLOB && s.frame.equals(f) && !s.mime.contains(m)) s.mime = s.mime.equals("MediaSource") || s.mime.length() == 0 ? m : s.mime + ", " + m; changed(); }
    else if (t.equals("blob")) add(u, m, "Media Source / Blob", f, f, 0, 0, 0);
    else if (u.length() == 0) return;
    else if (t.equals("net")) { if (Probe.part(u, m)) { parts++; changed(); } else add(u, m, "Netzwerk", f, f, 0, 0, 0); }
    else if (t.equals("link")) add(u, m, "Link", f, f, 0, 0, 0);
    else if (t.equals("el")) { if (img.length() == 0) img = o.optString("p"); add(u, m, f.equals(page) || frames.isEmpty() ? "Videoelement" : "Videoelement im iFrame", f, f, o.optInt("w"), o.optInt("h"), o.optInt("d")); }
  }
  private void add(String url, String mime, String how, String ref, String frame, int w, int h, int secs) {
    int i = url.indexOf('#'); String key = i > 0 ? url.substring(0, i) : url; if (!key.startsWith("http") && !key.startsWith("blob:")) return; Probe.Src s = all.get(key); boolean neu = s == null;
    if (neu) { s = new Probe.Src(); s.url = key; s.kind = Probe.kind(key, mime); s.ad = Blocker.ad(key, page); all.put(key, s); } if (s.mime.length() == 0) s.mime = mime; if (!s.how.contains(how) ) s.how += (s.how.length() > 0 ? ", " : "") + how; if (s.referer.length() == 0) s.referer = ref; if (s.frame.length() == 0) s.frame = frame; if (w > 0) { s.w = w; s.h = h; } if (secs > 0 && s.secs == 0) s.secs = secs; if (s.kind == Probe.UNKNOWN) s.kind = Probe.kind(key, mime);
    if (neu) check(s); changed();
  }
  void check(final Probe.Src s) {
    s.checking = true; final Map<String,String> h = headers(s.url, ua, s.referer);
    CHECK.execute(() -> { final int w = s.w, g = s.h; Probe.check(s, h); Net.UI.post(() -> { s.checking = false; if (s.ok || s.drm) android.util.Log.i("DiziTV", "Quelle: " + s.type() + (s.drm ? " DRM" : "") + " [" + s.how + "] " + s.res() + " " + s.url); else android.util.Log.i("DiziTV", "Quelle nicht nutzbar: " + s.error + " [" + s.how + "] " + s.url); if (s.w == 0 && w > 0) { s.w = w; s.h = g; } if (s.ok && s.kind == Probe.FILE && (s.h == 0 || s.secs == 0)) meta(s, h); changed(); }); });
  }
  private void meta(final Probe.Src s, final Map<String,String> h) { META.execute(() -> { MediaMetadataRetriever m = new MediaMetadataRetriever(); try { m.setDataSource(s.url, h); final int w = num(m, 18), g = num(m, 19), d = num(m, 9); Net.UI.post(() -> { if (s.h == 0 && w > 0) { s.w = w; s.h = g; } if (s.secs == 0) s.secs = d / 1000.0; changed(); }); } catch (Throwable e) { } finally { try { m.release(); } catch (Throwable e) { } } }); }
  private static int num(MediaMetadataRetriever m, int k) { try { return Integer.parseInt(m.extractMetadata(k)); } catch (Exception e) { return 0; } }
  static Map<String,String> headers(String url, String ua, String ref) { Map<String,String> h = new HashMap<String,String>(); if (ua.length() > 0) h.put("User-Agent", ua); if (ref.startsWith("http")) h.put("Referer", ref); String c = url.startsWith("http") ? CookieManager.getInstance().getCookie(url) : null; if (c != null) h.put("Cookie", c); return h; }
  private void changed() { if (pending) return; pending = true; Net.UI.postDelayed(() -> { pending = false; if (cb != null) cb.changed(); }, 250); }

  /** Beste Quelle fuer eine Folge; kurze Videos (oft Vorspann) nur, wenn nichts Laengeres da ist. */
  Probe.Src pick() { Probe.Src k = null; for (Probe.Src s : list()) if (s.ok && !s.ad) { if (s.live || s.secs <= 0 || s.secs >= 120) return s; if (k == null || s.secs > k.secs) k = s; } return k; }
  /** Alle Medienquellen: abspielbare zuerst, dann nach Aufloesung und Dauer. Weggelassen wird nur, was nachweislich kein Medium ist. */
  List<Probe.Src> list() {
    List<Probe.Src> l = new ArrayList<Probe.Src>(); for (Probe.Src s : all.values()) if (s.media && (s.kind != Probe.UNKNOWN || s.checked && s.how.contains("Videoelement")) || !s.media && s.how.contains("Videoelement")) l.add(s);
    Collections.sort(l, (a, b) -> a.ad != b.ad ? (a.ad ? 1 : -1) : a.ok != b.ok ? (a.ok ? -1 : 1) : a.ok && a.best() != b.best() ? b.best() - a.best() : a.ok ? Double.compare(b.secs, a.secs) : 0); return l;
  }
  /** Dieselbe Quelle nach erneutem Laden (Adressen haben oft neue Schluessel im Fragezeichen-Teil). */
  Probe.Src same(String url) { String p = path(url); for (Probe.Src s : list()) if (s.ok && path(s.url).equals(p)) return s; return null; }
  private static String path(String u) { int q = u.indexOf('?'); String p = q < 0 ? u : u.substring(0, q); int i = p.lastIndexOf('/'); return i < 0 ? p : p.substring(i); }

  /** Mauszeiger fuer Fernbedienungen: Pfeile bewegen, OK klickt, am Rand wird gescrollt. */
  class Cursor extends View {
    float x, y; final Paint in = new Paint(1), out = new Paint(1); final Path p = new Path(); Cursor(Activity a) { super(a); in.setColor(0xFFFFFFFF); out.setColor(0xFF000000); out.setStyle(Paint.Style.STROKE); out.setStrokeWidth(Ui.dp(2)); float d = Ui.dp(1); p.moveTo(0, 0); p.lineTo(0, 22 * d); p.lineTo(6 * d, 17 * d); p.lineTo(10 * d, 25 * d); p.lineTo(14 * d, 23 * d); p.lineTo(10 * d, 15 * d); p.lineTo(17 * d, 15 * d); p.close(); }
    @Override protected void onSizeChanged(int w, int h, int a, int b) { if (a == 0) { x = w / 2f; y = h / 2f; } }
    @Override protected void onDraw(Canvas c) { c.translate(x, y); c.drawPath(p, out); c.drawPath(p, in); }
    void move(int dx, int dy, int rep) { float s = Ui.dp(rep < 3 ? 14 : rep < 10 ? 26 : 44); x += dx * s; y += dy * s; if (y < 0 || y > getHeight() - Ui.dp(8)) web.scrollBy(0, (int) (dy * s * 2.5f)); if (x < 0 || x > getWidth() - Ui.dp(8)) web.scrollBy((int) (dx * s * 2.5f), 0); x = Math.max(0, Math.min(x, getWidth() - Ui.dp(8))); y = Math.max(0, Math.min(y, getHeight() - Ui.dp(8))); invalidate(); }
    void click() { long t = SystemClock.uptimeMillis(); for (int i = 0; i < 2; i++) { MotionEvent m = MotionEvent.obtain(t, t + i * 60, i == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP, x, y, 0); m.setSource(InputDevice.SOURCE_TOUCHSCREEN); web.dispatchTouchEvent(m); m.recycle(); } }
  }
  boolean key(KeyEvent e) {
    if (!open || cursor == null) return false; int k = e.getKeyCode(); boolean d = e.getAction() == KeyEvent.ACTION_DOWN; int r = e.getRepeatCount();
    switch (k) { case KeyEvent.KEYCODE_DPAD_LEFT: if (d) cursor.move(-1, 0, r); return true; case KeyEvent.KEYCODE_DPAD_RIGHT: if (d) cursor.move(1, 0, r); return true; case KeyEvent.KEYCODE_DPAD_UP: if (d) cursor.move(0, -1, r); return true; case KeyEvent.KEYCODE_DPAD_DOWN: if (d) cursor.move(0, 1, r); return true; case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (d && r == 0) cursor.click(); return true; } return false;
  }
}
