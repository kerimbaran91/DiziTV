package com.kerim.dizitv;
import android.util.Log; import androidx.webkit.JavaScriptReplyProxy; import java.util.*; import org.json.*;
/**
 * Serien- und Folgenerkennung fuer beliebige Webseiten (Auswertung in js/eps.js, ohne Domainlisten).
 * Liest nur die Uebersicht ein: Staffeln und Seiten der Liste nacheinander, jede hoechstens einmal. Folgenseiten werden erst bei Auswahl geoeffnet.
 * Mit "target" sucht sie stattdessen den Knopf einer Folge, die keine eigene Adresse hat, und drueckt ihn einmal.
 */
class Folgen {
  interface Done { void on(Series s); }
  private static class Step { String u = "", q = "", frame = ""; int season; }
  final Scanner sc; final Runnable changed; final Done done; boolean auto, force, running, stopped; Ep target; String note = "";
  private final LinkedHashMap<String,JSONObject> rep = new LinkedHashMap<String,JSONObject>(); private final Map<String,JavaScriptReplyProxy> to = new HashMap<String,JavaScriptReplyProxy>();
  private final LinkedHashMap<String,Ep> eps = new LinkedHashMap<String,Ep>(); private final ArrayDeque<Step> pages = new ArrayDeque<Step>(), seasons = new ArrayDeque<Step>(); private final Set<String> seen = new HashSet<String>();
  private String group = "", name = "", here; private int season, idle; private boolean loading, overTried, clicked; private long clickAt;
  Folgen(Scanner s, boolean a, Ep t, Runnable c, Done d) { sc = s; auto = a; target = t != null && t.click.length() > 0 ? t : null; changed = c; done = d; here = s.page; seen.add(key(s.page)); if (a) Net.UI.postDelayed(watch, 1000); }

  /** Neue Seite im Scanner: alte Funde gelten nicht mehr. */
  void moved() { rep.clear(); to.clear(); loading = false; }
  void stop() { stopped = true; running = false; Net.UI.removeCallbacks(watch); Net.UI.removeCallbacks(settle); Net.UI.removeCallbacks(next); }
  /** Nach dem Klick auf eine Folge darf die Seite auch zu einer anderen Webseite wechseln. */
  boolean mayLeave() { return clicked && android.os.SystemClock.elapsedRealtime() - clickAt < 10000; }
  void report(JSONObject o, JavaScriptReplyProxy p) {
    if (stopped || loading) return; String f = o.optString("f"); if (p != null) to.put(f, p); JSONObject alt = rep.get(f); if (alt != null && alt.toString().equals(o.toString())) return; if (o.optBoolean("top")) for (Iterator<JSONObject> i = rep.values().iterator(); i.hasNext();) if (i.next().optBoolean("top")) i.remove(); rep.put(f, o);
    if (target != null || running) { Net.UI.removeCallbacks(settle); Net.UI.postDelayed(settle, target != null ? (season == target.season ? 900 : 60) : 1200); } changed.run();
  }
  private final Runnable settle = new Runnable() { public void run() { if (stopped) return; if (target != null) press(); else if (running) take(); } };
  private final Runnable next = new Runnable() { public void run() { if (!stopped && running) go(); } };
  /** Automatik: startet das Einlesen, sobald eine eindeutige Folgenliste da ist und die Seite selbst kein Video zeigt. */
  private final Runnable watch = new Runnable() { public void run() {
    if (stopped || running || !auto) return; Net.UI.postDelayed(this, 1000); if (sc.open || !force && sc.pick() != null) return; long t = android.os.SystemClock.elapsedRealtime() - sc.t0;
    if (sure() != null) { start(""); return; } if (t > 6000 && zones() >= 2) { start(""); return; }
    if (t > 8000 && !overTried) for (JSONObject o : rep.values()) { String u = o.optString("over"); if (u.length() > 0 && seen.add(key(u))) { overTried = true; Log.i("DiziTV", "Folgenuebersicht: " + u); load(u); return; } }
  } };

  private static String key(String u) { int i = u.indexOf('#'); return i < 0 ? u : u.substring(0, i); }
  private List<JSONObject> groups(JSONObject o) { List<JSONObject> l = new ArrayList<JSONObject>(); JSONArray a = o.optJSONArray("groups"); for (int i = 0; a != null && i < a.length(); i++) l.add(a.optJSONObject(i)); return l; }
  private static int size(JSONObject g) { JSONArray a = g.optJSONArray("items"); return a == null ? 0 : a.length(); }
  private JSONObject sure() { JSONObject b = null; for (JSONObject o : rep.values()) for (JSONObject g : groups(o)) if (g.optBoolean("sure") && (b == null || g.optInt("score") > b.optInt("score"))) b = g; return b; }
  /** Steht auf dieser Seite eine Serie statt eines Videos? */
  boolean serie() { return sure() != null || zones() >= 2; }
  private int zones() { int n = 0; for (JSONObject o : rep.values()) { JSONArray a = o.optJSONArray("seasons"); if (a != null) n = Math.max(n, a.length()); } return n; }
  /** Zeile oben in der Quellenliste: {Titel, Erklaerung} oder null. */
  String[] offer() {
    if (running) { TreeSet<Integer> t = new TreeSet<Integer>(); for (Ep e : eps.values()) t.add(e.season); int left = pages.size() + seasons.size(); return new String[]{"Folgen werden eingelesen \u2026  " + eps.size() + (t.size() > 1 ? "  \u00b7  " + t.size() + " Staffeln" : ""), (left > 0 ? "Noch " + left + (left == 1 ? " Seite" : " Seiten") + "  \u00b7  " : "") + "OK: mit den bisher gefundenen Folgen \u00f6ffnen"}; }
    JSONObject g = sure(); if (g != null) return new String[]{size(g) + " Folgen gefunden", "OK: als Serie mit allen Staffeln einlesen"}; int z = zones(); return z > 0 ? new String[]{z + (z == 1 ? " Staffel gefunden" : " Staffeln gefunden"), "OK: Folgen der Staffeln einlesen"} : null;
  }
  /** Nicht eindeutige Listen zur Auswahl von Hand: {Kennung, Titel, Erklaerung}. */
  List<String[]> maybe() {
    List<String[]> l = new ArrayList<String[]>(); JSONObject s = sure(); for (JSONObject o : rep.values()) for (JSONObject g : groups(o)) if (g != s) { JSONArray a = g.optJSONArray("items"); if (size(g) < 2) continue; int lo = 1 << 30, hi = 0; StringBuilder b = new StringBuilder(); for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i); lo = Math.min(lo, x.optInt("e")); hi = Math.max(hi, x.optInt("e")); if (i < 3) b.append(i > 0 ? ", " : "").append("\u201e").append(cut(x.optString("x"), 40)).append("\u201c"); } l.add(new String[]{g.optString("g"), "M\u00f6gliche Folgenliste: " + a.length() + " Eintr\u00e4ge (" + lo + "\u2013" + hi + ")", "OK: diese Liste nehmen  \u00b7  " + b}); } return l;
  }
  private static String cut(String s, int n) { return s.length() > n ? s.substring(0, n) + "\u2026" : s; }

  // ---------------- Uebersicht einlesen ----------------
  void start(String g) { if (running || stopped || sc.web == null) return; running = true; note = ""; group = g; Log.i("DiziTV", "Folgen einlesen: " + sc.now); here = sc.now; seen.add(key(here)); Net.UI.postDelayed(settle, 600); changed.run(); }
  private void take() {
    Net.UI.removeCallbacks(next); int neu = 0; Step more = null;
    for (JSONObject o : new ArrayList<JSONObject>(rep.values())) {
      int cur = o.optInt("cur"); if (cur == 0) cur = season; JSONObject g = null; for (JSONObject x : groups(o)) if (group.length() > 0 ? x.optString("g").equals(group) : x.optBoolean("sure")) { g = x; break; } if (g == null && group.length() > 0 && !eps.isEmpty()) for (JSONObject x : groups(o)) if (x.optBoolean("sure")) { g = x; break; }
      if (g != null) { if (name.length() == 0) name = title(o); JSONArray a = g.optJSONArray("items"); for (int i = 0; i < a.length(); i++) if (put(a.optJSONObject(i), cur)) neu++;
        JSONArray p = o.optJSONArray("pages"); for (int i = 0; p != null && i < p.length(); i++) { String u = p.optJSONObject(i).optString("u"); if (u.length() > 0 && seen.add(key(u))) { Step t = new Step(); t.u = u; t.season = cur; pages.add(t); } } if (o.optString("more").length() > 0) { more = new Step(); more.q = o.optString("more"); more.frame = o.optString("f"); more.season = cur; } }
      JSONArray z = o.optJSONArray("seasons"); for (int i = 0; z != null && i < z.length(); i++) { JSONObject x = z.optJSONObject(i); int n = x.optInt("n"); if (has(n) || n == cur && g != null || !seen.add("s" + n)) continue; Step t = new Step(); t.u = x.optString("u"); t.q = x.optString("q"); t.frame = o.optString("f"); t.season = n; seasons.add(t); }
    }
    Log.i("DiziTV", "Uebersicht: " + neu + " neue Folgen, gesamt " + eps.size() + ", offen " + pages.size() + " Seiten, " + seasons.size() + " Staffeln"); idle = neu > 0 ? 0 : idle + 1; if (idle >= 2) pages.clear(); if (neu > 0 && more != null) { step(more); return; } go();
  }
  private boolean has(int n) { for (Ep e : eps.values()) if (e.season == n) return true; return false; }
  private boolean put(JSONObject x, int cur) {
    int s = x.optInt("s"), n = x.optInt("e"); String u = x.optString("u"); if (s == 0) { if (u.length() > 0) for (Ep e : eps.values()) if (e.url.equals(u)) return false; s = cur > 0 ? cur : 1; } String k = s + "x" + n; Ep o = eps.get(k); if (o != null) { if (o.img.length() == 0) o.img = x.optString("i"); return false; }
    Ep e = new Ep(); e.season = s; e.num = n; e.text = x.optString("x"); e.title = label(e.text, n); e.img = x.optString("i"); if (u.length() > 0) { e.page = u; e.url = u; } else { e.page = here; e.click = x.optString("q"); e.url = here + "#dz" + k; } eps.put(k, e); return true;
  }
  /** Nur echte Titel anzeigen, nicht noch einmal die Nummer. */
  static String label(String t, int n) { String r = t.replaceFirst("(?i)^\\s*(?:(?:staffel|season|sezon|s)\\s*\\d+\\s*[.,:|x-]?\\s*)?(?:folge|episode|b[\u00f6o]l[\u00fcu]m|ep|e)?\\s*[.#]?\\s*0*" + n + "(?!\\d)\\s*\\.?\\s*(?:b[\u00f6o]l[\u00fcu]m|folge|episode)?\\s*[:|\u2013-]*\\s*", "").trim(); return cut(r, 80); }
  private String title(JSONObject o) { String h = o.optString("h").trim(), m = o.optString("m").trim(); String t = h.length() > 1 && h.length() < 80 ? h : m.split("\\s+[|\u2013\u2014-]\\s+")[0]; t = t.replaceFirst("(?i)\\s*[-|\u2013:]?\\s*(?:(?:alle|all|t[\u00fcu]m)\\s+(?:folgen|episoden|episodes|b[\u00f6o]l[\u00fcu]mler\\w*)|(?:staffel|season)\\s*\\d+|\\d+\\s*\\.?\\s*sezon|izle)\\s*$", "").trim(); return t.length() > 0 ? t : MainActivity.host(sc.page); }
  private void go() { if (sc.web == null) { finish(); return; } Step s = pages.poll(); if (s == null) { s = seasons.poll(); idle = 0; } while (s != null && s.q.length() + s.u.length() == 0) s = seasons.poll(); if (s == null) finish(); else step(s); }
  private void step(Step s) { season = s.season; Net.UI.removeCallbacks(next); if (s.u.length() > 0) { if (seen.contains("done " + key(s.u))) { go(); return; } seen.add("done " + key(s.u)); seen.add(key(s.u)); load(s.u); Net.UI.postDelayed(next, 15000); } else { click(s.frame, s.q); Net.UI.postDelayed(next, 7000); } changed.run(); }
  private void load(String u) { loading = true; rep.clear(); here = u; if (sc.web != null) sc.web.loadUrl(u); }
  private void click(String f, String q) { click(f, q, ""); }
  private void click(String f, String q, String text) { JavaScriptReplyProxy p = to.get(f); try { if (p != null) p.postMessage(new JSONObject().put("click", q).put("x", text).toString()); else if (sc.web != null) sc.web.evaluateJavascript("window.__dzclick&&window.__dzclick(" + JSONObject.quote(q) + "," + JSONObject.quote(text) + ")", null); } catch (Throwable e) { } }
  /** Fertig oder vom Nutzer abgekuerzt. */
  void finish() {
    if (!running) return; running = false; auto = false; Net.UI.removeCallbacks(next); Net.UI.removeCallbacks(settle); Log.i("DiziTV", "Folgen fertig: " + eps.size());
    if (eps.isEmpty()) { note = "In dieser Liste wurden keine Folgen gefunden. \u201eSeite anzeigen\u201c w\u00e4hlen, die Folgen\u00fcbersicht \u00f6ffnen und zur\u00fcckgehen."; pages.clear(); seasons.clear(); if (sc.web != null && !key(sc.now).equals(key(sc.page))) load(sc.page); changed.run(); return; }
    Series s = new Series(); s.page = sc.page; s.id = "w" + Integer.toHexString(sc.page.hashCode()); s.name = name; s.eps.addAll(eps.values()); sort(s); s.img = sc.img; for (Ep e : s.eps) { if (s.img.length() == 0) s.img = e.img; } for (Ep e : s.eps) if (e.img.length() == 0) { e.img = s.img; e.leer = true; } done.on(s);
  }
  static void sort(Series s) { Collections.sort(s.eps, (a, b) -> a.season != b.season ? a.season - b.season : a.num - b.num); }

  // ---------------- Folge ohne eigene Adresse ----------------
  private void press() {
    if (clicked) return;
    for (int pass = 0; pass < 2; pass++) for (JSONObject o : rep.values()) { int cur = o.optInt("cur") > 0 ? o.optInt("cur") : season; for (JSONObject g : groups(o)) { JSONArray a = g.optJSONArray("items"); for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i); int s = x.optInt("s") > 0 ? x.optInt("s") : cur > 0 ? cur : 1; if (s != target.season || x.optInt("e") != target.num || pass == 0 && !x.optString("x").equals(target.text)) continue; clicked = true; target = null; clickAt = android.os.SystemClock.elapsedRealtime(); Log.i("DiziTV", "Folge angeklickt: " + x.optString("x")); if (x.optString("u").length() > 0 && sc.web != null) sc.web.loadUrl(x.optString("u")); else click(o.optString("f"), x.optString("q"), x.optString("x")); return; } } }
    if (season == target.season) return; for (JSONObject o : rep.values()) { JSONArray z = o.optJSONArray("seasons"); for (int i = 0; z != null && i < z.length(); i++) { JSONObject x = z.optJSONObject(i); if (x.optInt("n") != target.season) continue; season = target.season; if (x.optString("u").length() > 0) load(x.optString("u")); else click(o.optString("f"), x.optString("q")); Net.UI.postDelayed(settle, 6000); return; } }
  }
}
