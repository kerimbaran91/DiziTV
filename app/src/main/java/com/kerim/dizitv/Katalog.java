package com.kerim.dizitv;
import android.content.SharedPreferences; import android.util.Log; import android.view.*; import android.widget.*; import androidx.webkit.JavaScriptReplyProxy; import java.util.*; import org.json.*;
/**
 * Videokatalog: zeigt eine Uebersicht oder Suchergebnisseite als Kacheln (Auswertung in js/kat.js) und laedt beim Blaettern nach.
 * Eigenstaendig: laeuft nur ueber "Als Videokatalog oeffnen". Serien- und Folgenerkennung kennen diese Klasse nicht.
 */
class Katalog {
  static class Kachel { String url = "", q = "", title = "", img = "", dur = ""; }
  final MainActivity act; final String page; String name = "", img = "", state = ""; final List<Kachel> list = new ArrayList<Kachel>(); final LinearLayout view; GridView grid; Scanner sc;
  private final Set<String> seen = new HashSet<String>(), pages = new HashSet<String>(); private JavaScriptReplyProxy to; private String cur, next = "", more = ""; private boolean loading, end, saved; private int stage, before, reported, reportedBefore, rounds, cw; int cols; private TextView title, sub, big; private BaseAdapter ad; private long t0 = android.os.SystemClock.elapsedRealtime();
  Katalog(MainActivity a, String url) { this(a, url, null); }
  /** v = nur als Vorschlagsleiste im Player: ohne Kopfzeile, ohne Merken, ohne naechste Seite. */
  private final Vorschlaege klein; private boolean fremd, gerollt; /** Aus einer Kachel eines anderen Katalogs geoeffnet: nicht auf der Startseite merken. */ boolean unter;
  Katalog(MainActivity a, String url, Vorschlaege v) { act = a; page = cur = url; klein = v; view = Ui.box(a, true); build(); if (v != null) seen.add(url.split("#")[0]); }
  private boolean da() { return klein != null ? klein.offen : act.screen == MainActivity.KATALOG; }
  private int rand() { return klein != null ? cols : cols * 3; }
  void breite() { int avail = Math.max(klein != null && klein.p.getWidth() > 0 ? klein.p.getWidth() : 0, klein != null && klein.p.getWidth() > 0 ? 0 : Math.max(act.root.getWidth(), act.getResources().getDisplayMetrics().widthPixels)) - Ui.dp(klein != null ? 60 : 66), c = Math.max(2, avail / Ui.dp(214)), w = (avail - (c - 1) * Ui.dp(6)) / c; if (w == cw) return; cols = c; cw = w; grid.setNumColumns(cols); if (ad != null) { int i = grid.getSelectedItemPosition(); grid.setAdapter(ad); if (i > 0) grid.setSelection(i); } }
  /** Auf einer Seite mitlesen, die ohnehin geladen ist. Sie wird dabei nicht gesteuert und nicht geschlossen. */
  void mitlesen(Scanner s) { fremd = true; end = true; quelle = s; s.vor = this; s.web.evaluateJavascript("window.__dzkv=1;" + Js.KAT + ";window.__dzkat&&__dzkat.neu();", null); }
  /** Diese Seite ist jetzt zu: weitere Vorschlaege wuerden beim Blaettern leise nachgeladen. */
  private Scanner quelle; void frei() { fremd = false; end = false; if (quelle != null) { quelle.vor = null; quelle = null; } to = null; }
  void leise() { before = list.size(); gerollt = false; ladeAb = android.os.SystemClock.elapsedRealtime(); load(page); Net.UI.postDelayed(anfang, 4500); }
  /** Auch ohne neue Kacheln beim Laden: durchrollen. */
  private final Runnable anfang = new Runnable() { public void run() { if (sc == null || gerollt || !loading) return; if (!sc.fertig() && android.os.SystemClock.elapsedRealtime() - ladeAb < 11000) Net.UI.postDelayed(this, 700); else rollen(); } }; private long ladeAb;
  private long rolltBis; private boolean hasEnde() { return android.os.SystemClock.elapsedRealtime() < rolltBis; }
  private static String ende(String u) { try { String p = java.net.URI.create(u.split("[?#]")[0]).getPath(); while (p.endsWith("/")) p = p.substring(0, p.length() - 1); return p.substring(p.lastIndexOf('/') + 1); } catch (Exception e) { return ""; } }
  /** Dieselbe Seite unter einer etwas anderen Adresse: das laufende Video ist kein Vorschlag. */
  private boolean selbst(String u) { String a = ende(u), b = ende(page); return klein != null && b.length() >= 6 && a.equals(b) && u.indexOf('?') < 0 && page.indexOf('?') < 0; }
  /** Vorschlaege gelesen: Seite wieder schliessen, damit nur das Video laeuft. */
  private final Runnable ruhe = new Runnable() { public void run() { if (wunsch != null || loading) return; if (klein.offen && !end) { Net.UI.postDelayed(this, 8000); return; } if (sc != null) Log.i("DiziTV", "Vorschlaege: Seite geschlossen"); stop(); } };

  private void build() {
    if (klein == null) kopf(); raster(); }
  private FrameLayout platz;
  private void kopf() {
    view.setPadding(Ui.dp(42), Ui.dp(20), Ui.dp(24), 0); LinearLayout h = Ui.box(act, false); h.setGravity(Gravity.CENTER_VERTICAL); title = Ui.tv(act, MainActivity.host(page), 24, Ui.TXT, true, 1); h.addView(title, new LinearLayout.LayoutParams(0, -2, 1)); h.addView(Ui.button(act, "Neu laden", v -> { if (unter) act.unterKatalog(page, false); else act.katalog(page); }), Ui.lp(-2, -2, 0, 10, 0, 10, 0)); h.addView(Ui.button(act, "Seite anzeigen", v -> open()), Ui.lp(-2, -2, 0, 0, 0, 10, 0)); h.addView(Ui.button(act, "Nach Videos scannen", v -> act.scanner(page, act.blockAds(), false))); view.addView(h, -1, -2);
    sub = Ui.tv(act, "", 14, Ui.MUT, false, 2); sub.setPadding(0, Ui.dp(4), 0, Ui.dp(10)); view.addView(sub); FrameLayout f = platz = new FrameLayout(act); view.addView(f, new LinearLayout.LayoutParams(-1, 0, 1)); big = Ui.tv(act, "", 16, Ui.MUT, false, 5); big.setGravity(Gravity.CENTER); f.addView(big, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
  }
  private void raster() {
    grid = new GridView(act); breite(); grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH); grid.setSelector(new android.graphics.drawable.ColorDrawable(0)); grid.setVerticalScrollBarEnabled(false); grid.setClipToPadding(false); grid.setPadding(0, 0, 0, Ui.dp(24)); grid.setVerticalSpacing(Ui.dp(4)); grid.setHorizontalSpacing(Ui.dp(6)); Player.setDefaultHighlight(grid); if (platz != null) platz.addView(grid, -1, -1);
    ad = new BaseAdapter() { public int getCount() { return list.size(); } public Object getItem(int i) { return list.get(i); } public long getItemId(int i) { return i; }
      public View getView(int i, View v, ViewGroup p) { Ui.Card c = v == null ? Ui.card(act, -1, (cw - Ui.dp(12)) * 9 / 16, true) : (Ui.Card) v.getTag(); if (v == null) c.title.setMaxLines(2); Kachel k = list.get(i); Net.image(c.img, k.img); c.title.setText(k.title); Ep e = new Ep(); e.url = id(k); int ps = act.store.startPos(e), d = act.store.dur(e); c.sub.setText(ps > 0 && d > 0 ? "noch " + Ui.time(Math.max(0, d - ps)) : k.dur); act.progress(c, e, false); return c.root; } };
    grid.setAdapter(ad); grid.setOnItemClickListener((p, v, i, x) -> wahl(list.get(i))); grid.setOnFocusChangeListener((v, on) -> grid.invalidateViews());
    grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() { public void onItemSelected(AdapterView<?> p, View v, int i, long x) { if (i >= list.size() - rand()) mehr(); } public void onNothingSelected(AdapterView<?> p) { } });
    grid.setOnScrollListener(new AbsListView.OnScrollListener() { public void onScrollStateChanged(AbsListView v, int s) { } public void onScroll(AbsListView v, int a, int n, int all) { if (all > 0 && act.touch && a + n >= all - cols) mehr(); } });
  }
  String id(Kachel k) { return "v" + Integer.toHexString((k.url.length() > 0 ? k.url : page + "|" + k.title).hashCode()); }
  /** Zurueck im Katalog: gleiche Stelle, gleicher Fokus. */
  void zeigen() { act.show(view, MainActivity.KATALOG); ad.notifyDataSetChanged(); text(); if (list.isEmpty()) act.focus(((ViewGroup) view.getChildAt(0)).getChildAt(1)); else act.focus(grid); }
  void start() { Log.i("DiziTV", "Katalog: " + page); state = "Seite wird geladen \u2026"; zeigen(); load(page); }

  private void load(String u) {
    cur = u; pages.add(u); loading = true; reported = 0; if (sc == null || sc.web == null) { sc = new Scanner(act, act.webHost, u, act.blockAds(), null); sc.kat = this; sc.ask = act::askOpen; sc.leise = klein != null; fremd = false; sc.start(); } else sc.web.loadUrl(u); Net.UI.removeCallbacks(late); Net.UI.postDelayed(late, 15000); text();
  }
  void stop() { Net.UI.removeCallbacks(late); Net.UI.removeCallbacks(settled); Net.UI.removeCallbacks(druck); Net.UI.removeCallbacks(ruhe); Net.UI.removeCallbacks(ende); Net.UI.removeCallbacks(anfang); rolltBis = 0; wunsch = null; if (sc != null) { sc.stop(); sc = null; } to = null; loading = false; }
  void open() { if (sc == null || sc.web == null) load(cur); if (sc.web != null) { sc.show(true); act.toast("Pfeile bewegen den Zeiger, OK klickt, Zur\u00fcck zeigt die Kacheln"); } }
  /** Zurueck-Taste, solange die Webseite sichtbar ist. */
  boolean close() { if (sc == null || !sc.open) return false; if (sc.hideCustom()) return true; sc.show(false); post(new String[]{"kat", "neu"}); zeigen(); return true; }
  private void post(String[] a) { JSONObject o = new JSONObject(); try { for (int i = 0; i < a.length; i += 2) o.put(a[i], a[i + 1]); if (to != null) to.postMessage(o.toString()); else if (sc != null && sc.web != null) sc.web.evaluateJavascript("window.__dzkat&&__dzkat[" + JSONObject.quote(o.optString("kat")) + "](" + o + ")", null); } catch (Throwable e) { } }

  void report(JSONObject o, JavaScriptReplyProxy p) {
    if (sc == null && !fremd) return; if (p != null) to = p; JSONArray a = o.optJSONArray("list"); int neu = 0; boolean mehrInfo = false; if (a != null) for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i); Kachel k = new Kachel(); k.url = x.optString("u"); k.q = x.optString("q"); k.title = x.optString("t"); k.img = x.optString("i"); k.dur = x.optString("d"); if (selbst(k.url)) continue; String key = k.url.length() > 0 ? k.url : k.title + "|" + k.dur + "|" + k.img; if (!seen.add(key)) { if (k.img.length() > 0 || k.dur.length() > 0) for (Kachel y : list) if (y.url.length() > 0 && y.url.equals(k.url)) { if (y.img.length() == 0 && k.img.length() > 0) { y.img = k.img; mehrInfo = true; } if (y.dur.length() == 0 && k.dur.length() > 0) { y.dur = k.dur; mehrInfo = true; } break; } continue; } list.add(k); neu++; }
    reported = Math.max(reported, a == null ? 0 : a.length()); String f = o.optString("next"); next = f.length() > 0 && !pages.contains(f) ? f : ""; more = o.optString("more"); if (name.length() == 0) { String h = o.optString("h"), m = o.optString("m"); name = h.length() > 1 && h.length() < 90 ? h : m.split("\\s+[|\u2013\u2014-]\\s+")[0]; }
    if (mehrInfo && neu == 0) ad.notifyDataSetChanged(); if (img.length() == 0) img = o.optString("p"); if (neu > 0) { boolean first = list.size() == neu; if (first) Log.i("DiziTV", "Katalog: erste Kacheln nach " + (android.os.SystemClock.elapsedRealtime() - t0) + " ms"); ad.notifyDataSetChanged(); if (first && klein == null && act.screen == MainActivity.KATALOG && !sc.open) act.focus(grid); if (img.length() == 0) img = list.get(0).img; if (!saved && !unter && klein == null) { saved = true; merken(act.store.prefs(), page, name.length() > 0 ? name : MainActivity.host(page), img); } }
    if (wunsch != null) { finden(a); return; } if (klein != null && loading && gerollt && sc != null && hasEnde()) { text(); return; } if (loading) { Net.UI.removeCallbacks(settled); if (list.size() > before) Net.UI.postDelayed(settled, 600); else if (klein != null && gerollt && reported > 0 && before > 0) { Net.UI.removeCallbacks(late); Net.UI.postDelayed(late, 1500); } } text();
  }
  private final Runnable settled = new Runnable() { public void run() { Net.UI.removeCallbacks(late); loading = false; stage = 0; rounds = 0; Log.i("DiziTV", "Katalog: " + list.size() + " Videos"); text(); int i = grid.getSelectedItemPosition(); if (da() && (list.size() < rand() || i >= list.size() - rand())) mehr(); if (klein != null && !loading && !gerollt && sc != null) { /* einmal durchrollen: viele Seiten laden ihre Vorschlaege erst dann */ rollen(); return; } if (klein != null && !loading) Net.UI.postDelayed(ruhe, 1500); } };
  /** Nichts Neues gekommen: naechsten Weg versuchen (Knopf, naechste Seite, ans Ende rollen), danach ist der Katalog vollstaendig. */
  private final Runnable late = new Runnable() { public void run() { if (sc == null) { loading = false; return; } loading = false; if (sc.pageError.length() > 0 && list.isEmpty()) { state = sc.pageError; schluss(); return; } if (reported > reportedBefore && rounds++ < 40) { weiter(); return; } stage++; if (stage > 3) { Log.i("DiziTV", (klein != null ? "Vorschlaege" : "Katalog") + " vollstaendig: " + list.size()); schluss(); return; } weiter(); } };
  /** Einmal ganz durchrollen; so lange gilt die Seite als ladend, auch wenn zwischendurch Neues kommt. */
  private void rollen() { gerollt = true; loading = true; stage = 1; rolltBis = android.os.SystemClock.elapsedRealtime() + 10900; Net.UI.removeCallbacks(late); Net.UI.removeCallbacks(settled); post(new String[]{"kat", "durch"}); Net.UI.postDelayed(ende, 11000); }
  /** Nach dem Durchrollen kam nichts mehr. */
  private final Runnable ende = new Runnable() { public void run() { if (!loading) return; loading = false; Net.UI.removeCallbacks(late); Net.UI.removeCallbacks(settled); before = list.size(); Log.i("DiziTV", "Vorschlaege gelesen: " + list.size()); text(); if (da() && grid.getSelectedItemPosition() >= list.size() - rand()) { mehr(); if (loading) return; } Net.UI.postDelayed(ruhe, 500); } };
  private void schluss() { end = true; text(); if (klein != null) Net.UI.postDelayed(ruhe, 100); }
  void mehr() { if (wunsch != null || loading || end || !da()) return; Net.UI.removeCallbacks(ruhe); Net.UI.removeCallbacks(ende); before = list.size(); if (sc == null || sc.web == null) { stage = 1; reportedBefore = 0; load(cur); return; } stage = Math.max(1, stage); weiter(); }
  private void weiter() {
    before = list.size(); reportedBefore = reported; if (stage <= 1 && more.length() > 0) { loading = true; post(new String[]{"kat", "mehr", "q", more}); warten(5000); return; } if (klein == null && stage <= 2 && next.length() > 0) { stage = 2; load(next); reportedBefore = 0; return; } stage = 3; loading = true; post(new String[]{"kat", "mehr"}); warten(4000);
  }
  private void warten(long ms) { Net.UI.removeCallbacks(late); Net.UI.postDelayed(late, ms); text(); }
  private void text() { if (klein != null) { klein.neu(); return; } title.setText(name.length() > 0 ? name : MainActivity.host(page)); sub.setText(MainActivity.host(page) + "  \u00b7  " + (list.isEmpty() ? end ? "Keine Videos" : state : list.size() + " Videos" + (loading ? "  \u00b7  weitere werden geladen \u2026" : end ? "" : "+"))); big.setText(!list.isEmpty() ? "" : end ? (sc != null && sc.pageError.length() > 0 ? sc.pageError : "Auf dieser Seite wurden keine Videokacheln gefunden.\n\n\u201eSeite anzeigen\u201c \u00f6ffnet sie, etwa um Cookies oder das Alter zu best\u00e4tigen.\n\u201eNach Videos scannen\u201c sucht direkt nach Videos.") : "Videos werden gesucht \u2026"); }

  /** Kachel gewaehlt: erst jetzt wird diese eine Seite geoeffnet und das Hauptvideo gesucht. */
  private void wahl(Kachel k) {
    if (k.url.length() == 0) { suchen(k); return; }
    Log.i("DiziTV", "Kachel: " + k.title + " " + k.url); stop(); if (k.url.length() > 0 && Store.slug(k.url) != null) { if (klein != null) act.closePlayer(); act.lastUrl = k.url; act.scan(Store.slug(k.url)); return; }
    spielen(k);
  }
  private void spielen(Kachel k) { Series s = act.store.get(id(k)); if (s == null) s = serie(k); if (klein != null) act.empfohlen(s); else act.launch(s, 0, act.store.startPos(s.eps.get(0))); }
  private Series serie(Kachel k) { Series s = new Series(); s.id = id(k); s.name = k.title.length() > 0 ? k.title : MainActivity.host(page); s.img = k.img; s.kachel = true; Ep e = new Ep(); e.url = s.id; e.page = k.url.length() > 0 ? k.url : cur; e.katq = k.q; e.text = k.title; e.title = s.name; e.img = k.img; e.num = 1; e.dur = k.dur.contains(":") ? k.dur : ""; e.video = k.dur.length() > 0; s.eps.add(e); return s; }

  /** Kachel ohne Adresse: auf der Uebersicht druecken und das Ziel abfangen. Ist sie nach einer Rueckkehr noch nicht geladen, wird erst bis dorthin nachgeladen. */
  private Kachel wunsch; private int suche;
  private void suchen(Kachel k) { wunsch = k; suche = 0; state = "Video wird ge\u00f6ffnet \u2026"; act.toast("Video wird ge\u00f6ffnet \u2026"); Net.UI.removeCallbacks(late); Net.UI.removeCallbacks(settled); loading = false; if (sc == null || sc.web == null) { load(page); Net.UI.removeCallbacks(late); } else { sc.fang = null; post(new String[]{"kat", "neu"}); } Net.UI.removeCallbacks(druck); Net.UI.postDelayed(druck, 9000); }
  private void finden(JSONArray a) {
    final Kachel k = wunsch; if (k == null || a == null || sc == null || sc.fang != null) return; for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i); if (!x.optString("t").equals(k.title) || k.dur.length() > 0 && !x.optString("d").equals(k.dur)) continue; sc.fang = u -> { if (wunsch != k) return; wunsch = null; Net.UI.removeCallbacks(druck); k.url = u; Log.i("DiziTV", "Kachel fuehrt zu: " + u); wahl(k); }; post(new String[]{"kat", "klick", "q", x.optString("q"), "x", k.title}); return; }
    if (suche++ < 60) { if (more.length() > 0) post(new String[]{"kat", "mehr", "q", more}); else post(new String[]{"kat", "mehr"}); Net.UI.removeCallbacks(druck); Net.UI.postDelayed(druck, 9000); }
  }
  /** Kein Ziel bekommen: die Seite oeffnet ihren Player wohl an Ort und Stelle. Dann dort druecken und suchen. */
  private final Runnable druck = new Runnable() { public void run() { Kachel k = wunsch; if (k == null) return; wunsch = null; stop(); spielen(k); } };

  // ---- Gemerkte Kataloge fuer die Startseite, getrennt von den Serien ----
  static List<JSONObject> alle(SharedPreferences p) { List<JSONObject> l = new ArrayList<JSONObject>(); try { JSONArray a = new JSONArray(p.getString("kataloge", "[]")); for (int i = 0; i < a.length(); i++) l.add(a.getJSONObject(i)); } catch (JSONException e) { } return l; }
  static void merken(SharedPreferences p, String u, String n, String i) { try { JSONArray a = new JSONArray(); a.put(new JSONObject().put("u", u).put("n", n).put("i", i)); for (JSONObject o : alle(p)) if (!o.optString("u").equals(u)) a.put(o); p.edit().putString("kataloge", a.toString()).apply(); } catch (JSONException e) { } }
  static void loeschen(SharedPreferences p, String u) { JSONArray a = new JSONArray(); for (JSONObject o : alle(p)) if (!o.optString("u").equals(u)) a.put(o); p.edit().putString("kataloge", a.toString()).apply(); }
}
