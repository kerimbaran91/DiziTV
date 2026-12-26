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
  interface Hit { void on(Probe.Src s); }
  /** Was ueber ein sichtbares Videoelement bekannt ist (auch wenn seine Adresse nur ein Blob ist). */
  static class El { String id = ""; double area; int secs; boolean playing, bg, ad; long since, seen; }
  interface Ask { void open(String url, Runnable yes); }
  private static final ExecutorService CHECK = Executors.newFixedThreadPool(4), META = Executors.newFixedThreadPool(2);
  final Activity act; final Host host; final String page; Cb cb; WebView web; volatile String ua = ""; boolean open, closed, messages; String title = "", img = "", pageError = "", drmSystem = ""; boolean encrypted, mse; int parts, over; final java.util.concurrent.atomic.AtomicInteger ads = new java.util.concurrent.atomic.AtomicInteger(); int popups; final boolean block; Ask ask; Series forS; Ep forE; Folgen eps; Hit hit; Runnable web2; Trace tr = new Trace("");  boolean quick, fired, adhint, hushed; long dom, firstOk, firstTap; private long lastTap; final Map<String,JavaScriptReplyProxy> to = new HashMap<String,JavaScriptReplyProxy>(); final Map<String,El> els = new HashMap<String,El>(); Bild page2; private final Map<String,Map<String,String>> heads = Collections.synchronizedMap(new LinkedHashMap<String,Map<String,String>>() { @Override protected boolean removeEldestEntry(Map.Entry<String,Map<String,String>> e) { return size() > 300; } }); private final ArrayDeque<String> unknown = new ArrayDeque<String>(); private final Set<String> tested = new HashSet<String>(); volatile String now; private boolean loaded; private String allowed = ""; final Set<String> frames = new LinkedHashSet<String>(); final LinkedHashMap<String,Probe.Src> all = new LinkedHashMap<String,Probe.Src>(); final long t0 = SystemClock.elapsedRealtime(); private boolean pending; Cursor cursor;
  Scanner(Activity a, Host h, String url, boolean blockAds, Cb c) { act = a; host = h; page = url; now = url; block = blockAds; cb = c; }

  /** Nur fuer die Vorschlagsleiste, waehrend das Hauptvideo laeuft: Seite ohne Ton und ohne Mediendateien lesen. Eingebettete Player duerfen laden (manche Seiten zeigen ihre Vorschlaege erst danach), spielen aber nichts ab. */
  volatile boolean leise; /** Fuer ein Standbild: normal suchen, aber nur die Seite stummschalten, nicht das Geraet. */ boolean nurBild; private boolean stummeSeite() { return nurBild && WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO); }
  Katalog vor; private static final String NIX = "window.__dzkv=1;try{HTMLMediaElement.prototype.play=function(){return new Promise(function(){});};}catch(e){}";
  void stumm() { leise = true; if (web != null && WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) WebViewCompat.setAudioMuted(web, true); Web.quiet(act, false); }
  private static boolean unnoetig(WebResourceRequest q, String u) { if (q.isForMainFrame()) return false; int k = Probe.kind(u, ""); if (k != Probe.UNKNOWN || Probe.part(u, "")) return true; Map<String,String> h = q.getRequestHeaders(); if (h != null) for (Map.Entry<String,String> e : h.entrySet()) if (e.getKey().equalsIgnoreCase("Range")) return true; return false; }

  void start() {
    try { web = new WebView(act); } catch (Throwable e) { pageError = "WebView fehlt auf diesem Ger\u00e4t"; changed(); return; }
    WebSettings w = web.getSettings(); w.setJavaScriptEnabled(true); w.setDomStorageEnabled(true); w.setMediaPlaybackRequiresUserGesture(leise); w.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW); w.setUseWideViewPort(true); w.setLoadWithOverviewMode(true); w.setSupportMultipleWindows(true); w.setJavaScriptCanOpenWindowsAutomatically(false);
    ua = w.getUserAgentString().replace("; wv", "").replaceFirst("Version/[0-9.]+ ", ""); w.setUserAgentString(ua); CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
    messages = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER); boolean early = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT); Set<String> every = Collections.singleton("*");
    if (messages) WebViewCompat.addWebMessageListener(web, "dzv", every, (v, m, origin, main, reply) -> { if (v == web) try { JSONObject o = new JSONObject(String.valueOf(m.getData())); if (o.optString("id").length() > 0) to.put(o.optString("id"), reply); if (o.optString("t").equals("kat")) kachel(o, reply); else if (o.optString("t").equals("eps")) { if (eps != null) eps.report(o, reply); } else report(o); } catch (JSONException e) { } });
    final String clean = block ? Js.CLEAN.replace("__CSS__", JSONObject.quote(Blocker.css(page))) : ""; if (early) { if (leise) WebViewCompat.addDocumentStartJavaScript(web, NIX, every); if (kat != null || katq.length() > 0) WebViewCompat.addDocumentStartJavaScript(web, Js.KAT, every); if (kat == null) { WebViewCompat.addDocumentStartJavaScript(web, Js.SCAN, every); WebViewCompat.addDocumentStartJavaScript(web, Js.EPS, every); } katWait = katq.length() > 0; if (block) WebViewCompat.addDocumentStartJavaScript(web, clean, every); }
    web.setWebChromeClient(new WebChromeClient() {
      /** Neue Fenster: Adresse erst ansehen, dann entscheiden. Ohne Werbeblocker laedt die sichtbare Seite sie direkt. */
      @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message m) { if (v != web) return false; final WebView t = new WebView(act); final boolean[] done = {false}; t.setWebViewClient(new WebViewClient() { private void got(String u) { if (done[0] || u == null || u.startsWith("about:")) return; done[0] = true; Net.UI.post(() -> { t.stopLoading(); t.destroy(); }); window(u); } @Override public boolean shouldOverrideUrlLoading(WebView x, WebResourceRequest q) { got(q.getUrl().toString()); return true; } @Override public void onPageStarted(WebView x, String u, Bitmap f) { got(u); } }); ((WebView.WebViewTransport) m.obj).setWebView(t); m.sendToTarget(); return true; }
      // Vollbildknopf der Webseite (nur bei "Seite anzeigen")
      @Override public void onShowCustomView(View v, CustomViewCallback c) { if (!open) { c.onCustomViewHidden(); return; } hideCustom(); custom = v; customCb = c; v.setBackgroundColor(0xFF000000); host.addView(v, -1, -1); }
      @Override public void onHideCustomView() { hideCustom(); }
      @Override public boolean onJsAlert(WebView v, String u, String m, JsResult r) { if (open) return false; r.cancel(); return true; } @Override public boolean onJsConfirm(WebView v, String u, String m, JsResult r) { if (open) return false; r.cancel(); return true; } });
    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageStarted(WebView v, String u, Bitmap f) { if (v != web) return; now = u; if (katWait && katAt > 0) los(); tr.once("Seite antwortet"); for (Iterator<El> i = els.values().iterator(); i.hasNext();) if (SystemClock.elapsedRealtime() - i.next().seen > 1500) i.remove(); if (eps != null) eps.moved(); if (!early && kat != null) v.evaluateJavascript(Js.KAT, null); else if (!early) { v.evaluateJavascript(Js.SCAN, null); v.evaluateJavascript(Js.EPS, null); if (block) v.evaluateJavascript(clean, null); } }
      @Override public void onPageFinished(WebView v, String u) { if (v == web) { loaded = true; tr.once("Seite vollst\u00e4ndig geladen"); if (kat != null) v.evaluateJavascript(Js.KAT, null); else { v.evaluateJavascript(Js.SCAN, null); v.evaluateJavascript(Js.EPS, null); } } }
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest q) { return request(q); }
      // Alle Webadressen sind erlaubt, auch auf andere Domains. Nur App-Links (intent:, market: ...) kann eine WebView technisch nicht laden.
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) { String s = String.valueOf(q.getUrl().getScheme()).toLowerCase(Locale.ROOT); if (!(s.equals("http") || s.equals("https") || s.equals("about") || s.equals("data") || s.equals("blob"))) return true; if (!q.isForMainFrame()) return false; String u = q.getUrl().toString(); if (fang != null) { Fang f = fang; fang = null; Net.UI.post(() -> f.ziel(u)); return true; } if (block) return leave(u); return !open && tapped() && !(eps != null && eps.mayLeave()) && !Blocker.site(Blocker.host(u)).equals(Blocker.site(Blocker.host(now))); }
      @Override public void onReceivedError(WebView v, WebResourceRequest q, WebResourceError e) { if (q.isForMainFrame()) { pageError = "Seite l\u00e4dt nicht: " + e.getDescription(); changed(); } }
      @Override public void onReceivedHttpError(WebView v, WebResourceRequest q, WebResourceResponse r) { if (q.isForMainFrame()) { pageError = "Seite: " + Probe.http(r.getStatusCode()); changed(); } }
      @Override public void onReceivedSslError(WebView v, SslErrorHandler x, SslError e) { x.cancel(); pageError = "Unsichere Verbindung: Das Zertifikat der Seite ist ung\u00fcltig"; changed(); }
      @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { if (v == web) { pageError = "Die Seite braucht zu viel Speicher f\u00fcr dieses Ger\u00e4t"; stop(); changed(); } return true; }
    });
    if (Build.VERSION.SDK_INT >= 24) ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() { @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest q) { return request(q); } });
    if (leise) stumm(); else if (stummeSeite()) WebViewCompat.setAudioMuted(web, true); else Web.quiet(act, true); if (prim) { Net.UI.postDelayed(nochmal, 8100); Net.UI.postDelayed(this::wake, 16200); } show(false); tr.at("Seitenaufruf"); web.loadUrl(page); if (!messages) poll();
  }
  private View custom; private WebChromeClient.CustomViewCallback customCb;
  boolean hideCustom() { if (custom == null) return false; View v = custom; WebChromeClient.CustomViewCallback c = customCb; custom = null; customCb = null; host.removeView(v); try { c.onCustomViewHidden(); } catch (Throwable e) { } return true; }
  /** Seite sichtbar machen (mit Zeiger fuer die Fernbedienung) oder unsichtbar weiterlaufen lassen. */
  void show(boolean on) {
    if (web == null) return; open = on; host.show(on); if (web.getParent() != null) host.removeView(web); if (cursor != null) { host.removeView(cursor); cursor = null; }
    android.util.DisplayMetrics m = act.getResources().getDisplayMetrics(); int w = Math.max(m.widthPixels, m.heightPixels), h = Math.min(m.widthPixels, m.heightPixels);
    host.addView(web, on ? new FrameLayout.LayoutParams(-1, -1) : leise ? new FrameLayout.LayoutParams(Ui.dp(960), Ui.dp(540)) : new FrameLayout.LayoutParams((w - Ui.dp(84)) / 2, h - Ui.dp(48))); web.setFocusable(on); web.setFocusableInTouchMode(on); if (!leise && !stummeSeite()) Web.quiet(act, !on);
    if (on) { web.evaluateJavascript("window.__dzoff=1", null); cursor = new Cursor(act); host.addView(cursor, -1, -1); web.requestFocus(); }
  }
  /** Fuer sehr alte WebViews ohne Nachrichtenkanal: nur das Hauptdokument, dazu wie immer alle Netzwerkanfragen. */
  private void poll() { Net.UI.postDelayed(() -> { if (web == null) return; web.evaluateJavascript("(function(){var q=window.__dzq||[];window.__dzq&&(window.__dzq.length=0);return JSON.stringify(q);})()", v -> { try { JSONArray a = new JSONArray((String) new JSONTokener(v).nextValue()); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (o.optString("t").equals("kat")) kachel(o, null); else if (o.optString("t").equals("eps")) { if (eps != null) eps.report(o, null); } else report(o); } } catch (Exception e) { } }); poll(); }, 1000); }
  /** Seite beenden, Liste behalten. */
  void stop() { if (closed) return; hideCustom(); closed = true; open = false; Net.UI.removeCallbacks(judge); Net.UI.removeCallbacks(deep); Net.UI.removeCallbacks(such); if (eps != null) eps.stop(); host.show(false); if (cursor != null) { host.removeView(cursor); cursor = null; } if (web != null) { WebView w = web; web = null; w.stopLoading(); if (w.getParent() != null) ((ViewGroup) w.getParent()).removeView(w); w.destroy(); } Web.quiet(act, false); }

  /** Hauptseite soll wechseln. true = nicht wechseln. Umleitungen beim ersten Laden und Wechsel innerhalb derselben Webseite sind frei. */
  private boolean leave(String u) {
    if (katWait && katAt > 0) return false; if (!loaded && !(tapped() && !open) || u.equals(allowed) || Blocker.site(Blocker.host(u)).equals(Blocker.site(Blocker.host(now)))) return false; popup(u); return true;
  }
  /** Neues Fenster: gleiche Webseite direkt laden, sonst wie ein Seitenwechsel behandeln. */
  private void window(String u) { if (web == null || !u.startsWith("http")) return; if (fang != null && !Blocker.ad(u, now, true)) { Fang f = fang; fang = null; f.ziel(u); return; } if (!block) { if (open) web.loadUrl(u); return; } if (Blocker.site(Blocker.host(u)).equals(Blocker.site(Blocker.host(now))) && !Blocker.ad(u, now, true)) { web.loadUrl(u); return; } popup(u); }
  private void popup(String u) {
    final boolean ad = Blocker.ad(u, now, true); if (!ad && !open && eps != null && eps.mayLeave()) { android.util.Log.i("DiziTV", "Folge fuehrt zu: " + u); Net.UI.post(() -> { if (web != null) { allowed = u; web.loadUrl(u); } }); return; } android.util.Log.i("DiziTV", (ad ? "Werbefenster blockiert: " : open ? "Nachfrage: " : "Seitenwechsel im Hintergrund verhindert: ") + u); if (ad || !open || ask == null) { popups++; changed(); return; }
    Net.UI.post(() -> { if (open) ask.open(u, () -> { if (web != null) { allowed = u; web.loadUrl(u); } }); });
  }
  private WebResourceResponse request(WebResourceRequest q) {
    final String u = q.getUrl().toString(); if (!u.startsWith("http")) return null; if (leise && unnoetig(q, u)) { android.util.Log.i("DiziTV", "Leise, nicht geladen: " + u); return new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0])); } final boolean ad = block && !q.isForMainFrame() && Blocker.ad(u, now); if (ad && Probe.kind(u, "") == Probe.UNKNOWN) { if (ads.incrementAndGet() <= 5) android.util.Log.i("DiziTV", "Werbung blockiert: " + u); Net.UI.post(this::changed); return new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0])); } Map<String,String> h = q.getRequestHeaders(); if (h != null) heads.put(norm(u), new HashMap<String,String>(h)); final boolean get = "GET".equals(q.getMethod()) && !q.isForMainFrame(); if (!adhint && AD.matcher(u).find()) adhint = true; String ref = "", range = null; if (h != null) for (Map.Entry<String,String> e : h.entrySet()) { if (e.getKey().equalsIgnoreCase("Referer")) ref = e.getValue(); if (e.getKey().equalsIgnoreCase("Range")) range = e.getValue(); }
    final String r = ref; final boolean ranged = range != null; Net.UI.post(() -> { if (web == null || !get && !q.isForMainFrame()) return; if (Probe.part(u, "")) { parts++; changed(); return; } int k = Probe.kind(u, ""); String l = u.toLowerCase(Locale.ROOT); if (k != Probe.UNKNOWN || ranged || l.contains("m3u8") || l.contains(".mpd")) add(u, "", "Netzwerk", r, "", 0, 0, 0); else if (get && !ad && !STATIC.contains(Probe.ext(u))) { unknown.add(u); if (unknown.size() > 80) unknown.poll(); if (hidden() != null) Net.UI.postDelayed(deep, 150); } }); return null;
  }
  private void el(JSONObject o) {
    if (kat != null || katWait) return;
    String id = o.optString("id"); El e = els.get(id); tr.once("Erster Player: Videoelement"); boolean bg = o.optInt("bg") == 1, ad = o.optInt("ad") == 1, play = o.optInt("pl") == 1; if (e == null) { e = new El(); e.id = id; els.put(id, e); } else if (bg && !e.bg) return; // Hintergrundvideo verdraengt das Hauptvideo desselben Rahmens nicht
    if (play && !e.playing) { e.since = SystemClock.elapsedRealtime(); tr.once("Video l\u00e4uft in der Seite"); } e.seen = SystemClock.elapsedRealtime(); e.playing = play; e.bg = bg; e.ad = ad; e.area = o.optDouble("a", 0); e.secs = o.optInt("d"); if (play && mse && (testing || want != null || !direct())) { Net.UI.removeCallbacks(deep); Net.UI.postDelayed(deep, 250); } wake();
  }
  private void report(JSONObject o) {
    if (web == null) return; String t = o.optString("t"), u = o.optString("u"), m = o.optString("m"), f = o.optString("f");
    if (t.equals("mem")) { Probe.Src s = add("data:" + m + ";base64," + android.util.Base64.encodeToString(o.optString("b").getBytes(java.nio.charset.StandardCharsets.UTF_8), android.util.Base64.NO_WRAP), m, "Von der Seite erzeugt", f, f, 0, 0, 0, o); return; }
    if (t.equals("el")) el(o); if (t.equals("page")) { title = m; img = o.optString("p"); changed(); } else if (t.equals("frame")) { if (u.startsWith("http") && frames.add(u)) changed(); } else if (t.equals("over")) { over++; android.util.Log.i("DiziTV", "Unsichtbare Werbeflaeche entfernt"); changed(); } else if (t.equals("enc")) { encrypted = true; wake(); changed(); } else if (t.equals("mse")) { mse = true; for (Probe.Src s : all.values()) if (s.kind == Probe.BLOB && s.frame.equals(f) && !s.mime.contains(m)) s.mime = s.mime.equals("MediaSource") || s.mime.length() == 0 ? m : s.mime + ", " + m; changed(); }
    else if (t.equals("tap")) tap(o); else if (t.equals("dom")) { dom = SystemClock.elapsedRealtime(); tr.once("Seitenger\u00fcst fertig"); wake(); Net.UI.removeCallbacks(such); Net.UI.postDelayed(such, 1500); if (prim) { stufen(); Net.UI.postDelayed(nochmal, 3600); Net.UI.postDelayed(this::wake, 4100); Net.UI.postDelayed(this::wake, 12100); } } else if (t.equals("st")) { if (page2 instanceof WebVid) ((WebVid) page2).state(o); }
    else if (t.equals("blob")) add(u, m, "Media Source / Blob", f, f, 0, 0, 0);
    else if (u.length() == 0) return;
    else if (t.equals("net")) { if (Probe.part(u, m)) { parts++; changed(); } else add(u, m, "Netzwerk", f, f, 0, 0, 0, o); }
    else if (t.equals("link")) add(u, m, "Link", f, f, 0, 0, 0);
    else if (t.equals("script")) { Probe.Src s = add(u, m, "Quelltext", f, f, 0, 0, 0, o); if (s != null) s.script = true; }
    else if (t.equals("src")) add(u, m, "source-Element", f, f, 0, 0, 0, o);
    else if (t.equals("el")) { if (img.length() == 0) img = o.optString("p"); add(u, m, f.equals(page) || frames.isEmpty() ? "Videoelement" : "Videoelement im iFrame", f, f, o.optInt("w"), o.optInt("h"), o.optInt("d"), o); }
  }
  private static final java.util.regex.Pattern AD = java.util.regex.Pattern.compile("[/._?&=-](vast|vpaid|vmap|preroll|ima3|imasdk|adserver|adtag)[/._?&=-]", 2);
  private static final Set<String> STATIC = new HashSet<String>(Arrays.asList("js", "mjs", "css", "png", "jpg", "jpeg", "gif", "webp", "avif", "svg", "ico", "woff", "woff2", "ttf", "otf", "mp3", "aac", "m4a", "vtt", "srt", "html", "htm", "map", "wasm"));
  private static String norm(String u) { int i = u.indexOf('#'); return i > 0 ? u.substring(0, i) : u; }
  private boolean tapped() { return SystemClock.elapsedRealtime() - lastTap < 3000; }
  /** Spielt die Seite ein Video, dessen Quelle noch unbekannt ist (Media Source)? */
  private El hidden() { if (direct() && !testing && want == null) return null; El b = null; for (El e : els.values()) if (!e.bg && !e.ad && (e.playing || mse) && (b == null || e.area > b.area)) b = e; return b; }
  private boolean direct() { for (Probe.Src s : all.values()) if (s.ok && !s.failed && !s.ad && !side(s) && !(prim && Einordnung.weg(this, s))) return true; return false; }
  /** Vorspann, Hintergrund oder schon zu Ende: nicht das eigentliche Video. */
  private static boolean side(Probe.Src s) { return s.adlike || s.ended || s.bg; }
  private boolean waiting() { for (Probe.Src s : all.values()) if (s.checking && !s.failed && s.kind != Probe.BLOB) return true; return false; }
  /** Die Seite spielt, aber keine Adresse ist erkennbar (etwa weil ein Worker laedt): bisher unbekannte Anfragen einmal am Inhalt pruefen. */
  private final Runnable deep = new Runnable() { public void run() { if (web == null || hidden() == null) return; int n = 0; while (!unknown.isEmpty() && n < 8) { final String u = unknown.poll(); String p = u.indexOf('?') > 0 ? u.substring(0, u.indexOf('?')) : u, dir = p.substring(0, p.lastIndexOf('/') + 1) + "#" + p.substring(p.lastIndexOf('/') + 1).replaceAll("\\d+", "9"); if (tested.size() > 120 || !tested.add(dir)) continue; n++; final Probe.Src s = new Probe.Src(); s.url = u; CHECK.execute(() -> { Probe.check(s, headers(s), true); Net.UI.post(() -> { if (web != null && s.ok && !Probe.part(s.url, s.mime)) { tr.once("Quelle am Inhalt erkannt"); Probe.Src x = add(s.url, s.mime, "Inhaltspr\u00fcfung", "", "", 0, 0, 0, null); if (x != null && !x.ok) { x.tries = 1; x.checking = false; x.checked = true; x.kind = s.kind; x.ok = true; x.media = true; x.container = s.container; x.size = s.size; x.sizes.addAll(s.sizes); x.live = s.live; log(x); wake(); } } }); }); } if (!unknown.isEmpty()) Net.UI.postDelayed(this, 300); } };

  /** Kommt von selbst nichts: Seite durchsuchen lassen, bis eine Quelle da ist. */
  private boolean suching; private final Runnable such = new Runnable() { public void run() {
    if (kat != null || closed || web == null || open || SystemClock.elapsedRealtime() - t0 > 90000) return; boolean da = want != null && !wantPage() ? match() != null : direct(); if (!da) for (El e : els.values()) if (e.playing && !e.bg && !e.ad && want == null) da = true;
    if (da) { if (suching) { suching = false; for (JavaScriptReplyProxy p : new ArrayList<JavaScriptReplyProxy>(to.values())) post(p, "halt", 0); } return; }
    if (fired || hushed || eps != null && (eps.target != null || eps.running || eps.auto && eps.offer() != null)) { Net.UI.postDelayed(this, 1000); return; }
    if (!suching) { suching = true; tr.at("Seite wird durchsucht"); } for (JavaScriptReplyProxy p : new ArrayList<JavaScriptReplyProxy>(to.values())) post(p, "such", 0); Net.UI.postDelayed(this, 700);
  } };
  // ---------------- Echte Beruehrung ----------------
  private void tap(JSONObject o) {
    if (kat != null || katWait || open || fired || hushed || web == null || eps != null && (eps.target != null || eps.running) || (want == null || match() != null) && direct() && (quick || !o.optString("k").equals("b"))) return; if (("g".equals(o.optString("k")) || "m".equals(o.optString("k"))) && eps != null && eps.auto && eps.offer() != null) return; long t = SystemClock.elapsedRealtime(); if (t - lastTap < 250) return; lastTap = t; if (firstTap == 0) firstTap = t;
    float x = (float) (o.optDouble("x") * web.getWidth()), y = (float) (o.optDouble("y") * web.getHeight()); if (!(x >= 0 && y >= 0 && x <= web.getWidth() && y <= web.getHeight())) return; tr.at("Ber\u00fchrung auf den Player"); touch(x, y);
  }
  private void touch(float x, float y) { final long t = SystemClock.uptimeMillis(); MotionEvent d = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0); d.setSource(InputDevice.SOURCE_TOUCHSCREEN); web.dispatchTouchEvent(d); d.recycle(); Net.UI.postDelayed(() -> { if (web == null) return; MotionEvent u = MotionEvent.obtain(t, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0); u.setSource(InputDevice.SOURCE_TOUCHSCREEN); web.dispatchTouchEvent(u); u.recycle(); }, 45); }

  // ---------------- Hauptvideo bestimmen ----------------
  /** Punkte aus Groesse, Wiedergabe, Dauer und Art. Nichts davon schliesst ein Video aus, es bestimmt nur die Reihenfolge. */
  int score(Probe.Src s) { return score(s, true); }
  private int score(Probe.Src s, boolean run) {
    double area = s.area, secs = s.secs; boolean play = s.playing, bg = s.bg, ad = s.adlike; if (!s.el && (s.kind == Probe.HLS || s.kind == Probe.DASH)) { El e = els.get(s.fid); if (e == null) for (El x : els.values()) if (!x.bg && (e == null || x.area > e.area)) e = x; if (e != null) { area = e.area; if (secs <= 0) secs = e.secs; play |= e.playing; ad |= e.ad; } }
    int n = 0; if (area >= 0) n += (int) (Math.min(area, 1) * 40); if (play && run) n += 20; if (s.live) n += 15; else if (secs > 0) n += secs >= 600 ? 30 : secs >= 240 ? 22 : secs >= 60 ? 12 : 0; if (s.kind == Probe.HLS || s.kind == Probe.DASH) n += 15; if (s.best() >= 720) n += 4; if (bg) n -= 40; if (ad) n -= 25; if (s.ad) n -= 60; if (s.ended) n -= 40; if (s.script && !s.el) n -= 5; if (WORDS.matcher(s.url).find()) n -= 25; return n;
  }
  private static final java.util.regex.Pattern WORDS = java.util.regex.Pattern.compile("trailer|teaser|preview|fragman|preroll|tanitim|promo|vorschau", 2);
  /** Zeichen dafuer, dass es nicht das Hauptvideo ist. Dann wird kurz auf ein besseres gewartet, ausgeschlossen wird nichts. */
  private boolean doubt(Probe.Src s) { return s.bg || s.ad || s.adlike || s.ended || WORDS.matcher(s.url).find() || s.el && s.area >= 0 && s.area < 0.08 || adhint && s.secs > 0 && s.secs < 90 && !s.live; }
  /** Ist die Quelle eindeutig, also ohne aehnlich gute andere? (Fuer das direkte Abspielen aus der Quellenliste.) */
  private boolean einzig(Probe.Src s) { for (Probe.Src x : all.values()) if (x != s && x.kind != Probe.BLOB && (x.ok || x.checking) && !Einordnung.weg(this, x)) return false; return true; }
  boolean alone(Probe.Src s) { for (Probe.Src x : all.values()) if (x != s && !x.ad && !x.failed && x.kind != Probe.BLOB && x.media && (x.ok ? score(x, false) > score(s, false) - 15 : !x.checked && x.kind != Probe.UNKNOWN)) return false; return !doubt(s); }
  /** Bewertet nach jedem Ereignis neu und uebergibt sofort, sobald ein klarer Treffer da ist. */
  /** Gewaehlte Quelle fuer alle Folgen ("HLS|1280x720|3"), sonst null. lost = es gibt sie auf dieser Seite nicht. */
  String want, note = ""; Runnable lost; boolean testing; private long otherAt, newAt; final Probe.Src seite = new Probe.Src(); { seite.kind = Probe.PAGE; seite.url = "seite:"; seite.ok = true; seite.bits = 0; }
  private boolean wantPage() { return want != null && want.startsWith("Webseiten-Player"); }
  /** Gewaehlte Art und Aufloesung, z. B. HLS 1280x720. "Bild und Ton" bestimmt nur die Reihenfolge: Angaben der Seite dazu sind oft falsch, geprueft wird beim Abspielen. */
  Probe.Src match() {
    String[] p = want.split("\\|", -1); boolean both = p[0].endsWith(" + Ton"); Probe.Src k = null; int best = -1;
    if (both) for (Probe.Src s : new ArrayList<Probe.Src>(all.values())) if (s.ok && !s.looked && s.bits == 0) look(s);
    for (Probe.Src s : both ? pairs() : new ArrayList<Probe.Src>(all.values())) {
      if (!s.ok || s.failed || !kind(s.type()).equals(kind(p[0]))) continue; String r = s.top(); if (p[1].length() > 0 && r.length() == 0 && !s.looked) { look(s); continue; }
      int n = p[1].equals(r) ? 4000 : p[1].length() > 0 && s.sizes.contains(p[1]) ? 3000 : p[1].length() > 0 && r.length() > 0 && r.split("x")[0].equals(p[1].split("x")[0]) ? 2000 : -1; if (n < 0) continue; // gleiche Breite reicht: 1280x720 und 1280x534 ist dieselbe Qualitaetsstufe
      n += (s.bits == 3 ? 600 : s.bits == 0 ? 300 : 0) + (s.script && !s.el && !s.net ? 0 : 150) + score(s) + 200; if (n > best) { best = n; k = s; } }
    return k;
  }
  private static String kind(String t) { return t.startsWith("HLS") || t.startsWith("DASH") ? t : t.endsWith(" + Ton") ? "Datei + Ton" : "Datei"; }
  private boolean looking() { for (Probe.Src s : all.values()) if (s.looking || s.checking && s.kind != Probe.BLOB) return true; return false; }
  /** Nachsehen, ob Bild und Ton enthalten sind. */
  void look(final Probe.Src s) {
    if (s.looked || s.looking || s.kind == Probe.BLOB || s.kind == Probe.PAGE || s.kind == Probe.BOTH || !s.ok) return; s.looking = true; final Map<String,String> h = headers(s);
    META.execute(() -> { int[] r = null; try { if (!closed) r = Vid.look(act, s.url, s.kind, h); } catch (Throwable e) { } final int[] q = r; Net.UI.post(() -> { s.looking = false; s.looked = true; if (q != null) { if (q[0] != 0) s.bits = q[0]; if (s.top().length() == 0 && q[1] > 0) { s.w = q[1]; s.h = q[2]; } android.util.Log.i("DiziTV", "Inhalt: " + s.type() + " " + s.top() + " " + s.parts() + " " + s.url); } changed(); wake(); }); });
  }
  /** Unterlisten kennen ihre Aufloesung nur aus der Hauptliste. */
  private void kids() { for (Probe.Src m : all.values()) if (m.kids != null) for (Probe.Src s : all.values()) { Object[] k = s == m ? null : m.kids.get(s.url); if (k == null) continue; if (((String) k[0]).length() > 0) s.sizes.add((String) k[0]); if ((Integer) k[1] != 0 && s.bits == 0) s.bits = (Integer) k[1]; } }
  /** Bild und Ton nur getrennt vorhanden: passende Paare bilden. */
  private final Map<String,Probe.Src> pairs = new HashMap<String,Probe.Src>();
  List<Probe.Src> pairs() {
    List<Probe.Src> l = new ArrayList<Probe.Src>(); for (Probe.Src v : all.values()) if (v.ok && v.bits == 1 && !v.ad) { Probe.Src best = null; int n = -1; for (Probe.Src a : all.values()) if (a.ok && a.bits == 2) { int c = 0; while (c < Math.min(a.url.length(), v.url.length()) && a.url.charAt(c) == v.url.charAt(c)) c++; if (c > n) { n = c; best = a; } } if (best == null) continue; String id = v.url + "\n" + best.url; Probe.Src p = pairs.get(id); if (p == null) { p = new Probe.Src(); p.kind = Probe.BOTH; p.base = v.kind; p.url = v.url; p.sound = best; p.container = v.container; p.ok = true; p.checked = true; p.bits = 3; p.looked = true; pairs.put(id, p); } p.sizes.addAll(v.sizes); p.w = v.w; p.h = v.h; p.secs = v.secs; p.live = v.live; p.el = v.el; p.area = v.area; p.how = "Bild und Ton aus zwei Quellen"; l.add(p); } return l;
  }
  /** Alles, was sich auf der Testseite waehlen laesst: Bild und Ton zuerst, Halbes und Nichtabspielbares unten. */
  List<Probe.Src> options() {
    List<Probe.Src> l = new ArrayList<Probe.Src>(list()); l.addAll(pairs()); if (web != null && messages && main() != null && main().area > 0) l.add(seite); final Map<Probe.Src,Integer> r = new IdentityHashMap<Probe.Src,Integer>(); for (Probe.Src s : l) r.put(s, !s.ok ? 6 : s.ad ? 5 : s.kind == Probe.PAGE ? 3 : s.bits == 3 ? 1 : s.bits == 0 ? 2 : 4); Collections.sort(l, (a, b) -> !r.get(a).equals(r.get(b)) ? r.get(a) - r.get(b) : a.ok && b.ok ? score(b) - score(a) : 0); return l;
  }
  /** Nur fuer Katalogkacheln: Hauptvideo ohne Vorschauclips bestimmen. katq = Kachel ohne eigene Adresse, wird auf der Uebersicht gedrueckt. */
  Katalog kat; boolean prim, alles, katWait; String katq = "", katx = ""; private boolean still; interface Fang { void ziel(String url); } Fang fang; private long katAt;
  void kachel(JSONObject o, JavaScriptReplyProxy p) { if (vor != null) { vor.report(o, p); return; } if (kat != null) { kat.report(o, p); return; } if (!katWait || katAt > 0 || o.optJSONArray("list") == null || o.optJSONArray("list").length() == 0) return; katAt = SystemClock.elapsedRealtime(); tr.at("Kachel wird ge\u00f6ffnet"); try { p.postMessage(new JSONObject().put("kat", "klick").put("q", katq).put("x", katx).toString()); } catch (Throwable e) { } Net.UI.postDelayed(() -> los(), 2500); }
  private void los() { if (!katWait) return; katWait = false; all.clear(); els.clear(); }
  /** Was die Quellenliste zeigt: ohne "alles" nur Hauptvideo und vollstaendige Alternativen. */
  List<Probe.Src> sichtbar() { List<Probe.Src> l = options(); if (alles) return l; List<Probe.Src> r = new ArrayList<Probe.Src>(); boolean ok = false; for (Probe.Src s : l) if (!Einordnung.weg(this, s)) { r.add(s); if (s.ok && s.kind != Probe.PAGE) ok = true; } if (ok) return r; for (Probe.Src s : l) if (s.ok && s.kind != Probe.PAGE && !s.ad) return l; return r.isEmpty() ? l : r; }
  void alleZeigen(boolean on) { alles = on; if (on) for (Probe.Src s : new ArrayList<Probe.Src>(all.values())) if (s.tries == 0 && !s.ok && !s.checking && !closed) check(s); changed(); }
  boolean pageFirst, pageTried; private long pageFrom = SystemClock.elapsedRealtime(), pageWait = 12000;
  final Runnable judge = new Runnable() { public void run() {
    if (closed || fired || hit == null) return; Net.UI.removeCallbacks(this); long t = SystemClock.elapsedRealtime(); Probe.Src s = pick();
    if (want != null && !wantPage()) { s = match(); if (s == null) { boolean other = pick() != null; if (!other) for (El x : els.values()) if (x.playing && !x.bg && !x.ad) other = true; if (!other) return; if (otherAt == 0) otherAt = t; long left = Math.max(12000 - (t - t0), 6000 - (t - Math.max(otherAt, newAt))); if (left <= 0 && t - t0 < 30000 && (looking() || !loaded)) left = 400; if (left > 0) { Net.UI.postDelayed(this, Math.min(left, 1000)); return; } fired = true; tr.at("Gew\u00e4hlte Quelle nicht gefunden"); if (lost != null) lost.run(); return; } }
    if (pageFirst && !pageTried && web2 != null && messages) { El b = null; boolean ad = false; for (El x : els.values()) if (x.playing && !x.bg) { if (x.ad) ad = true; else if (b == null || x.area > b.area) b = x; } if (b != null) { fired = pageTried = true; tr.at("Player der Webseite \u00fcbernimmt"); web2.run(); return; } if (ad || t - pageFrom < pageWait) { Net.UI.postDelayed(this, ad ? 1000 : pageWait - (t - pageFrom) + 20); return; } }
    if (wantPage() && pageFirst && !pageTried) { fired = true; if (lost != null) lost.run(); return; }
    if (s != null && want == null && side(s)) for (El x : els.values()) if (x.playing && !x.bg && !x.ad) { s = null; break; }
    if (s != null) { if (firstOk == 0) firstOk = t; long wait = (s.adlike || adhint) && s.playing && !s.ended && s.secs > 0 && s.secs < 90 ? (long) (s.secs * 1000) + 3000 - (t - s.born) : s.ended ? 5000 - (t - s.born) : doubt(s) ? 5000 - (t - firstOk) : s.script && !s.el && !s.net ? (prim && einzig(s) ? 400 : 2000) - (t - s.born) : s.kind == Probe.FILE && !s.el ? 1200 - (t - s.born) : 0; if (wait <= 0) { fired = true; tr.at("Hauptvideo gew\u00e4hlt: " + s.type() + ", " + s.how + ", " + score(s) + " Punkte"); hit.on(s); } else Net.UI.postDelayed(this, wait); return; }
    El e = null; for (El x : els.values()) if (!x.bg && !x.ad && (x.playing || encrypted) && (e == null || x.area > e.area)) e = x; if (e == null || web2 == null || !messages || want != null) return; Net.UI.removeCallbacks(deep); Net.UI.post(deep); long wait = (encrypted ? 300 : 2500) - (t - e.since); if (wait > 0 || waiting() && t - e.since < 5000) { Net.UI.postDelayed(this, Math.max(300, wait)); return; }
    if (pageTried) return; fired = pageTried = true; tr.at("Keine direkte Quelle, Player der Webseite \u00fcbernimmt"); web2.run();
  } };
  void wake() { Net.UI.removeCallbacks(judge); Net.UI.post(judge); }
  /** Seite anhalten, waehrend der eigene Player startet. Sie bleibt bis zum ersten Bild geladen, falls die Quelle nicht spielt. */
  void hush(boolean on) { hushed = on; for (JavaScriptReplyProxy p : new ArrayList<JavaScriptReplyProxy>(to.values())) post(p, on ? "stop" : "wach", 0); }
  static void post(JavaScriptReplyProxy p, String cmd, long v) { try { p.postMessage(new JSONObject().put("cmd", cmd).put("v", v).toString()); } catch (Throwable e) { } }
  /** Quelle hat nicht gespielt: naechste versuchen, ohne die Seite neu zu laden. */
  boolean next(String url) { for (Probe.Src s : all.values()) if (s.url.equals(url)) s.failed = true; if (web == null) return false; fired = false; for (El e : els.values()) e.playing = false; // Zeigt die Seite einen Player, ist er jetzt der sicherste Weg, sonst die naechste Quelle
    if (!pageTried && (mse || encrypted || main() != null)) { pageFirst = true; pageFrom = SystemClock.elapsedRealtime(); pageWait = 7000; } hush(false); if (prim) for (JavaScriptReplyProxy p : new ArrayList<JavaScriptReplyProxy>(to.values())) post(p, "melde", 0); wake(); return true; }
  El main() { El b = null; for (El e : els.values()) if (!e.bg && (b == null || (e.playing ? 1 : 0) - (b.playing ? 1 : 0) > 0 || e.playing == b.playing && e.area > b.area)) b = e; return b; }
  /** Anfragekopf genau so, wie ihn der Browser fuer diese Adresse sendet. */
  Map<String,String> headers(Probe.Src s) {
    if (s.head != null) return s.head; Map<String,String> h = new HashMap<String,String>(), o = heads.get(norm(s.url)); if (o != null) for (Map.Entry<String,String> e : o.entrySet()) { String k = e.getKey().toLowerCase(Locale.ROOT); if (e.getValue() != null && !k.equals("range") && !k.equals("accept-encoding") && !k.equals("host") && !k.equals("cookie") && !k.startsWith("if-") && !k.equals("connection") && !k.equals("user-agent") && !k.equals("referer") && !k.equals("origin")) h.put(e.getKey(), e.getValue()); }
    String ref = o == null ? null : any(o, "referer"), f = s.frame.startsWith("http") ? s.frame : s.referer, fo = origin(f), so = origin(s.url); boolean cross = fo.length() > 0 && !fo.equals(so); if (ref == null && o == null && fo.length() > 0) ref = cross ? fo + "/" : f; if (ref != null) h.put("Referer", ref); String org = o == null ? null : any(o, "origin"); if (org == null && cross && s.kind != Probe.FILE) org = fo; if (org != null) h.put("Origin", org); h.put("User-Agent", ua); s.head = h; return h;
  }
  private static String any(Map<String,String> m, String k) { for (Map.Entry<String,String> e : m.entrySet()) if (e.getKey().equalsIgnoreCase(k)) return e.getValue(); return null; }
  static String origin(String u) { try { java.net.URL x = new java.net.URL(u); return x.getProtocol() + "://" + x.getHost() + (x.getPort() > 0 && x.getPort() != x.getDefaultPort() ? ":" + x.getPort() : ""); } catch (java.net.MalformedURLException e) { return ""; } }
  private static Map<String,String> cookies(Map<String,String> h, String url) { Map<String,String> r = new HashMap<String,String>(h); String c = CookieManager.getInstance().getCookie(url); if (c != null) r.put("Cookie", c); return r; }

  private void add(String url, String mime, String how, String ref, String frame, int w, int h, int secs) { add(url, mime, how, ref, frame, w, h, secs, null); }
  private Probe.Src add(String url, String mime, String how, String ref, String frame, int w, int h, int secs, JSONObject o) {
    if (kat != null || katWait) return null; // Uebersicht: Vorschaumedien werden gar nicht untersucht
    int i = url.indexOf('#'); String key = i > 0 ? url.substring(0, i) : url; if (!key.startsWith("http") && !key.startsWith("blob:") && !key.startsWith("data:")) return null; Probe.Src s = all.get(key); boolean neu = s == null;
    if (neu) { s = new Probe.Src(); s.url = key; s.born = newAt = SystemClock.elapsedRealtime(); s.kind = Probe.kind(key, mime); s.ad = Blocker.ad(key, page); all.put(key, s); } if (s.mime.length() == 0) s.mime = mime; if (!s.how.contains(how) ) s.how += (s.how.length() > 0 ? ", " : "") + how; if (s.referer.length() == 0) s.referer = ref; if (s.frame.length() == 0) s.frame = frame; if (w > 0) { s.w = w; s.h = h; } if (secs > 0 && s.secs == 0) s.secs = secs; if (s.kind == Probe.UNKNOWN) s.kind = Probe.kind(key, mime);
    if (how.equals("Netzwerk")) s.net = true; if (neu && s.kind != Probe.BLOB) tr.once("Erste Medienquelle: " + s.type() + ", " + how); if (o != null) { s.fid = o.optString("id"); String b = o.optString("b"); if (o.optString("t").equals("el")) { s.el = true; s.area = o.optDouble("a", 0); s.playing = o.optInt("pl") == 1; s.bg = o.optInt("bg") == 1; s.adlike = o.optInt("ad") == 1; boolean en = o.optInt("en") == 1; if (en && !s.ended) s.born = SystemClock.elapsedRealtime(); s.ended = en; if (secs < 0 && w > 0 && s.kind != Probe.BLOB) s.live = true; else if (secs > 0 && s.kind == Probe.FILE) s.live = false; s.mu = o.optInt("mu") == 1; s.lo = o.optInt("lo") == 1; s.gr = o.optInt("gr"); if (prim && s.gr >= 3 && !still) { still = true; for (JavaScriptReplyProxy p : new ArrayList<JavaScriptReplyProxy>(to.values())) post(p, "ruhe", 0); } } if (o.optInt("pv") == 1) s.pv = true; if (b.length() > 0 && !s.ok && !s.failed) { Probe.text(s, b, s.url.startsWith("data:") ? s.frame : s.url); s.checking = false; s.tries++; log(s); } }
    // Hat der Browser das Video schon geoeffnet, ist es abspielbar: keine eigene Anfrage noetig
    if (s.el && s.kind != Probe.BLOB && s.kind != Probe.HLS && s.kind != Probe.DASH && s.w > 0 && !s.ok && !s.failed) { if (s.kind == Probe.UNKNOWN) s.kind = Probe.FILE; s.ok = true; s.checked = true; s.checking = false; s.tries++; if (s.container.length() == 0) { String e = Probe.ext(s.url); s.container = e.equals("webm") ? "WebM" : Probe.FILES.contains(e) ? e.toUpperCase(Locale.ROOT) : ""; } log(s); }
    else if (neu && s.tries == 0 && s.pv && (prim || testing) && !alles) { } // Vorschau aus den Seitendaten: nicht pruefen
    else if (neu && s.tries == 0) { if (s.kind == Probe.BLOB) check(s); else { s.checking = true; final Probe.Src x = s; Net.UI.postDelayed(() -> { if (x.tries == 0 && !closed) check(x); }, how.equals("Netzwerk") || how.startsWith("Videoelement") ? 500 : 0); } }
    kids(); if (testing && s.ok && !s.ad && (alles || !Einordnung.weg(this, s))) look(s); changed(); wake(); return s;
  }
  void check(final Probe.Src s) {
    s.checking = true; s.tries++; final Map<String,String> h = cookies(headers(s), s.url); final long t = SystemClock.elapsedRealtime(); final Probe.Src q = new Probe.Src(); q.url = s.url; q.kind = s.kind; q.mime = s.mime;
    CHECK.execute(() -> { final int w = s.w, g = s.h; Probe.check(q, h, quick); Net.UI.post(() -> { s.checking = false; if (s.ok) return; s.kind = q.kind; s.mime = q.mime; s.error = q.error; s.ok = q.ok; s.drm = q.drm; s.media = q.media; s.container = q.container; s.size = q.size; s.live |= q.live; if (q.secs > 0) s.secs = q.secs; s.sizes.addAll(q.sizes); if (q.kids != null) s.kids = q.kids; if (q.bits != 0) s.bits = q.bits; kids(); if (testing && s.ok && !s.ad && (alles || !Einordnung.weg(this, s))) look(s); s.checked = true; if (s.kind != Probe.BLOB && s.media) tr.at("Quelle gepr\u00fcft in " + (SystemClock.elapsedRealtime() - t) + " ms: " + (s.ok ? s.type() + " ok" : s.error)); wake(); if (s.ok || s.drm) android.util.Log.i("DiziTV", "Quelle: " + s.type() + (s.drm ? " DRM" : "") + " [" + s.how + "] " + s.res() + " " + s.url); else android.util.Log.i("DiziTV", "Quelle nicht nutzbar: " + s.error + " [" + s.how + "] " + s.url); if (s.w == 0 && w > 0) { s.w = w; s.h = g; } if (!quick && s.ok && s.kind == Probe.FILE && !s.el && (s.h == 0 || s.secs == 0)) meta(s, h); changed(); }); });
  }
  private void log(Probe.Src s) { kids(); if (testing && s.ok && !s.ad && (alles || !Einordnung.weg(this, s))) look(s); if (s.drm) android.util.Log.i("DiziTV", "Quelle: " + s.type() + " DRM [" + s.how + "] " + s.url); if (s.ok) { android.util.Log.i("DiziTV", "Quelle: " + s.type() + " [" + s.how + "] " + s.res() + " " + s.url); tr.once("Quelle abspielbar ohne eigene Anfrage: " + s.type()); } }
  private void meta(final Probe.Src s, final Map<String,String> h) { META.execute(() -> { MediaMetadataRetriever m = new MediaMetadataRetriever(); try { m.setDataSource(s.url, h); final int w = num(m, 18), g = num(m, 19), d = num(m, 9); Net.UI.post(() -> { if (s.h == 0 && w > 0) { s.w = w; s.h = g; } if (s.secs == 0) s.secs = d / 1000.0; changed(); }); } catch (Throwable e) { } finally { try { m.release(); } catch (Throwable e) { } } }); }
  private static int num(MediaMetadataRetriever m, int k) { try { return Integer.parseInt(m.extractMetadata(k)); } catch (Exception e) { return 0; } }
  /** Gemerkte Quelle einer Folge; Cookies setzt der Player je Adresse. */
  static Map<String,String> map(String j) { try { JSONObject o = new JSONObject(j); Map<String,String> h = new HashMap<String,String>(); for (Iterator<String> i = o.keys(); i.hasNext();) { String k = i.next(); h.put(k, o.getString(k)); } return h; } catch (JSONException x) { return new HashMap<String,String>(); } }
  static Map<String,String> headers(Ep e) { return e.head.length() > 0 ? map(e.head) : headers(e.src, e.ua, e.ref); }
  static Map<String,String> headers(String url, String ua, String ref) { Map<String,String> h = new HashMap<String,String>(); if (ua.length() > 0) h.put("User-Agent", ua); if (ref.startsWith("http")) h.put("Referer", ref); return h; }
  private void changed() { if (pending) return; pending = true; Net.UI.postDelayed(() -> { pending = false; if (cb != null) cb.changed(); }, 250); }

  /** Beste Quelle nach Punkten. */
  Probe.Src pick() { Probe.Src k = null; for (Probe.Src s : all.values()) if (s.ok && !s.ad && !s.failed && !(prim && Einordnung.weg(this, s)) && (k == null || score(s) > score(k) || prim && score(s) == score(k) && besser(s, k))) k = s; return k != null || !prim ? k : notnagel(); }
  private static boolean besser(Probe.Src a, Probe.Src b) { int x = Einordnung.guete(a.url), y = Einordnung.guete(b.url); return x <= 1080 && (x > y || y > 1080); }
  /** Nur Katalogvideos: Kommt kein klares Hauptvideo, lag die Einordnung falsch. Dann gilt die beste ausgeblendete Quelle, statt gar nichts abzuspielen. */
  private Probe.Src notnagel() { long t = SystemClock.elapsedRealtime() - (dom > 0 ? dom : t0 + 4000); if (t < 4000) return null; Probe.Src k = null; for (Probe.Src s : all.values()) if (s.ok && !s.ad && !s.failed) { int z = Einordnung.zweifel(this, s); if (z == 0 || z == 1 && t < 12000) continue; if (k == null || score(s) > score(k) || score(s) == score(k) && besser(s, k)) k = s; } return k; }
  /** Verschiedene Aufloesungen desselben Videos stehen oft als Dateien in den Seitendaten: die beste davon ist keine Vorschau. */
  private void stufen() { if (!prim) return; Probe.Src k = null; int n = 0; for (Probe.Src s : all.values()) if (s.pv && Einordnung.guete(s.url) > 0) { n++; if (k == null || besser(s, k)) k = s; } if (n >= 2 && !k.ok && k.tries == 0) { k.pv = false; check(k); } }
  private final Runnable nochmal = new Runnable() { public void run() { if (closed || fired || !prim) return; for (Probe.Src s : new ArrayList<Probe.Src>(all.values())) if (s.pv && s.tries == 0 && !s.ok && !s.checking) check(s); wake(); } };
  boolean fertig() { return loaded; }
  /** Auf der Seite gibt es kein Video ausser Vorschauclips. */
  boolean nurVorschau() { if (mse || encrypted) return false; for (El e : els.values()) if (!e.bg) return false; for (Probe.Src s : all.values()) if (!s.ad && (!Einordnung.weg(this, s) || Einordnung.zweifel(this, s) == 2)) return false; return true; }
  /** Alle Medienquellen: abspielbare zuerst, dann nach Aufloesung und Dauer. Weggelassen wird nur, was nachweislich kein Medium ist. */
  List<Probe.Src> list() {
    List<Probe.Src> l = new ArrayList<Probe.Src>(); for (Probe.Src s : all.values()) if (s.media && (s.kind != Probe.UNKNOWN || s.checked && s.how.contains("Videoelement")) || !s.media && s.how.contains("Videoelement")) l.add(s);
    Collections.sort(l, (a, b) -> a.ad != b.ad ? (a.ad ? 1 : -1) : a.ok != b.ok ? (a.ok ? -1 : 1) : a.ok ? score(b) - score(a) : 0); return l;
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
    if (!open || cursor == null || custom != null) return false; int k = e.getKeyCode(); boolean d = e.getAction() == KeyEvent.ACTION_DOWN; int r = e.getRepeatCount();
    switch (k) { case KeyEvent.KEYCODE_DPAD_LEFT: if (d) cursor.move(-1, 0, r); return true; case KeyEvent.KEYCODE_DPAD_RIGHT: if (d) cursor.move(1, 0, r); return true; case KeyEvent.KEYCODE_DPAD_UP: if (d) cursor.move(0, -1, r); return true; case KeyEvent.KEYCODE_DPAD_DOWN: if (d) cursor.move(0, 1, r); return true; case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (d && r == 0) cursor.click(); return true; } return false;
  }
}
