package com.kerim.dizitv;
import java.util.*; import java.util.regex.*;
/**
 * Werbeblocker fuer den Scanner, vom Nutzer gewuenscht und abschaltbar. Liest die ueblichen Filterlisten (EasyList-Format).
 * Die aufgerufene Seite selbst wird nie gesperrt, nur fremde Werbeserver, die sie einbindet. Reines Java, ohne Android testbar.
 */
class Blocker {
  static class Rule { Pattern p; boolean third, popup; String[] on = {}, off = {}; }
  static class Rules { final Set<String> hosts = new HashSet<String>(), popups = new HashSet<String>(); final Map<String,List<Rule>> block = new HashMap<String,List<Rule>>(), allow = new HashMap<String,List<Rule>>(); final Map<String,List<String>> css = new HashMap<String,List<String>>(); int lines; }
  static volatile Rules rules = parse(new Rules(), base());
  /** Grundausstattung, falls die Listen noch nicht geladen sind. */
  static String base() { StringBuilder b = new StringBuilder(); for (String h : ("doubleclick.net googlesyndication.com googleadservices.com adservice.google.com 2mdn.net taboola.com outbrain.com criteo.com criteo.net adnxs.com rubiconproject.com pubmatic.com openx.net smartadserver.com adform.net amazon-adsystem.com mgid.com revcontent.com teads.tv popads.net popcash.net propellerads.com exoclick.com exosrv.com juicyads.com adsterra.com clickadu.com hilltopads.net onclickads.net onclicka.com trafficjunky.net adcash.com zedo.com yieldmo.com adskeeper.com admatic.com.tr reklamstore.com adcolony.com moatads.com scorecardresearch.com").split(" ")) b.append("||").append(h).append("^\n"); return b.toString(); }

  static Rules parse(Rules r, String text) { int a = 0, n = text.length(); while (a < n) { int e = text.indexOf('\n', a); if (e < 0) e = n; try { line(r, text.substring(a, e).trim()); } catch (RuntimeException x) { } a = e + 1; } return r; }
  private static final Pattern OPT = Pattern.compile("[\\w~,=|.\\-*]+"); private static final Set<String> SKIP = new HashSet<String>(Arrays.asList("document", "doc", "genericblock", "generichide", "elemhide", "ghide", "ehide", "shide", "specifichide", "csp", "removeparam", "redirect", "redirect-rule", "rewrite", "replace", "badfilter", "header", "permissions", "cookie", "stealth", "urlblock", "jsinject", "content", "extension", "network", "app", "webrtc", "inline-script", "inline-font", "removeheader", "jsonprune", "hls", "denyallow", "method", "to"));
  static void line(Rules r, String l) {
    if (l.length() < 4 || l.charAt(0) == '!' || l.charAt(0) == '[') return; int c = l.indexOf("##");
    if (c > 0) { String s = l.substring(c + 2); if (s.startsWith("^") || s.startsWith("+") || s.contains(":-abp") || s.contains(":has-text") || s.contains(":matches") || s.contains(":upward") || s.contains(":xpath") || s.contains("{") || s.contains(":contains") || s.contains(":remove") || s.contains(":style")) return; for (String d : l.substring(0, c).split(",")) if (!d.startsWith("~") && d.indexOf('*') < 0 && d.indexOf('/') < 0) add(r.css, d.toLowerCase(Locale.ROOT), s); r.lines++; return; }
    if (c == 0 || l.contains("#@#") || l.contains("#?#") || l.contains("#$#") || l.contains("#%#")) return;
    boolean ok = l.startsWith("@@"); if (ok) l = l.substring(2); if (!l.startsWith("||")) return; l = l.substring(2); Rule x = new Rule(); boolean typed = false; int d = l.lastIndexOf('$');
    if (d > 0 && OPT.matcher(l.substring(d + 1)).matches()) { for (String o : l.substring(d + 1).split(",")) { int q = o.indexOf('='); String k = q < 0 ? o : o.substring(0, q); if (SKIP.contains(k.replace("~", ""))) return; if (k.equals("third-party") || k.equals("3p")) x.third = true; else if (k.equals("popup")) x.popup = true; else if (k.equals("domain") || k.equals("from")) { List<String> on = new ArrayList<String>(), off = new ArrayList<String>(); for (String v : o.substring(q + 1).split("\\|")) if (v.startsWith("~")) off.add(v.substring(1)); else on.add(v); x.on = on.toArray(new String[0]); x.off = off.toArray(new String[0]); } else if (!k.equals("important") && !k.equals("match-case") && !k.equals("~third-party") && !k.equals("1p") && !k.equals("all")) typed = true; else if (k.equals("~third-party") || k.equals("1p")) return; } l = l.substring(0, d); }
    int e = 0; while (e < l.length() && "^/*:?|".indexOf(l.charAt(e)) < 0) e++; String h = l.substring(0, e).toLowerCase(Locale.ROOT), rest = l.substring(e); if (h.indexOf('.') < 0 || h.endsWith(".") || !h.matches("[\\p{L}\\d.-]+")) return; r.lines++; if (x.popup && typed) x.popup = false;
    boolean plain = rest.length() == 0 || rest.equals("^") || rest.equals("^*") || rest.equals("^|"); if (plain && !ok && x.on.length == 0 && x.off.length == 0) { (x.popup ? r.popups : r.hosts).add(h); return; }
    if (!plain) { StringBuilder b = new StringBuilder(); for (char k : rest.toCharArray()) b.append(k == '*' ? ".*" : k == '^' ? "(?:[^\\w.%-]|$)" : k == '|' ? "$" : Pattern.quote(String.valueOf(k))); x.p = Pattern.compile(b.toString(), Pattern.CASE_INSENSITIVE); } add(ok ? r.allow : r.block, h, x);
  }
  private static <T> void add(Map<String,List<T>> m, String k, T v) { List<T> l = m.get(k); if (l == null) m.put(k, l = new ArrayList<T>(2)); l.add(v); }

  static String host(String u) { int a = u.indexOf("://"); if (a < 0) return ""; a += 3; int e = a; while (e < u.length() && "/?#".indexOf(u.charAt(e)) < 0) e++; String h = u.substring(a, e); int i = h.lastIndexOf('@'); if (i >= 0) h = h.substring(i + 1); i = h.lastIndexOf(':'); if (i > 0 && h.indexOf(']') < i) h = h.substring(0, i); return h.toLowerCase(Locale.ROOT); }
  /** Zusammengehoerige Webseite, z. B. www.a.com.tr und cdn.a.com.tr -> a.com.tr */
  static String site(String host) { if (host.matches("[\\d.]+") || host.indexOf('.') < 0) return host; String[] p = host.split("\\."); int n = p.length, k = n >= 3 && p[n - 1].length() == 2 && p[n - 2].length() <= 3 ? 3 : 2; StringBuilder b = new StringBuilder(); for (int i = Math.max(0, n - k); i < n; i++) b.append(b.length() > 0 ? "." : "").append(p[i]); return b.toString(); }
  static boolean ad(String url, String page) { return ad(url, page, false); }
  static boolean ad(String url, String page, boolean popup) {
    String h = host(url), ph = host(page); if (h.length() == 0) return false; boolean cross = !site(h).equals(site(ph)); if (!cross) return false; Rules r = rules; int at = url.indexOf("://") + 3; at = url.indexOf('/', at); String rest = at < 0 ? "/" : url.substring(at); boolean hit = false;
    for (String s = h; ; ) { if (hit(r.allow.get(s), rest, ph, popup, true)) return false; if (!hit && (r.hosts.contains(s) || popup && r.popups.contains(s) || hit(r.block.get(s), rest, ph, popup, false))) hit = true; int i = s.indexOf('.'); if (i < 0 || s.indexOf('.', i + 1) < 0) break; s = s.substring(i + 1); } return hit;
  }
  private static boolean hit(List<Rule> l, String rest, String page, boolean popup, boolean allow) { if (l == null) return false; for (Rule x : l) { if (x.popup && !popup) continue; if (x.on.length > 0 && !in(x.on, page) || in(x.off, page)) continue; if (x.p == null) return true; Matcher m = x.p.matcher(rest); if (m.lookingAt()) return true; } return false; }
  private static boolean in(String[] d, String host) { for (String x : d) if (host.equals(x) || host.endsWith("." + x)) return true; return false; }
  static String css(String page) { StringBuilder b = new StringBuilder(); Map<String,List<String>> m = rules.css; for (String s = host(page); s.indexOf('.') > 0; s = s.substring(s.indexOf('.') + 1)) { List<String> l = m.get(s); if (l != null) for (String x : l) b.append(x).append("{display:none!important}\n"); } return b.toString(); }
}
