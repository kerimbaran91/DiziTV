package com.kerim.dizitv;
import java.util.regex.Pattern;
/** Ordnet gefundene Quellen ein: Vorschauclips, Hintergrundanimationen, Streamteile und einzelne Aufloesungen sind nicht das Hauptvideo. Veraendert nichts an den Quellen selbst. */
class Einordnung {
  private static final Pattern WORT = Pattern.compile("(^|[/_.-])(previews?|vorschau|thumbs?|hover|sprites?|storyboard|teaser|onizleme|animated|loop)([/_.-]|\\d|$)", 2), GUETE = Pattern.compile("(?<!\\d)(2160|1440|1080|720|480|360|240|144)(?!\\d)");
  private static boolean wort(String u) { int q = u.indexOf('?'), h = u.indexOf("://"); return WORT.matcher(u.substring(h < 0 ? 0 : Math.max(h + 3, u.indexOf('/', h + 3)), q < 0 || q < h + 3 ? u.length() : q)).find(); }
  /** Aufloesung, die in der Adresse steht, sonst 0. */
  static int guete(String u) { java.util.regex.Matcher m = GUETE.matcher(u); int n = 0; while (m.find()) n = Integer.parseInt(m.group(1)); return n; }
  /** Fuer den Notnagel: darf eine ausgeblendete Quelle doch das Hauptvideo sein? 0 = nie, 1 = nur wenn lange nichts anderes kommt, 2 = bald. */
  static int zweifel(Scanner sc, Probe.Src s) { String g = grund(sc, s); if (g.startsWith("Werbung") || g.startsWith("Adresse") || g.startsWith("Einzelne") || g.startsWith("Streamteil")) return 0; return wort(s.url) || s.secs > 0 && s.secs < 20 ? 1 : 2; }
  /** Grund, warum eine Quelle nur unter "Alle Medienquellen" steht, sonst "". Die Laenge allein reicht nie. */
  static String grund(Scanner sc, Probe.Src s) {
    if (s.kind == Probe.PAGE || s.kind == Probe.BOTH) return ""; if (s.ad) return "Werbung"; if (s.kind == Probe.BLOB) return "Adresse nur innerhalb der Webseite";
    for (Probe.Src m : sc.all.values()) if (m != s && m.ok && m.kids != null && m.kids.containsKey(s.url)) return "Einzelne Aufl\u00f6sung eines anderen Eintrags";
    if (s.kind == Probe.FILE && !s.el) { String p = muster(s.url); int n = 0; for (Probe.Src x : sc.all.values()) if (x.kind == Probe.FILE && !x.el && !x.script && muster(x.url).equals(p)) n++; if (!s.script && n >= 3) return "Streamteil"; if (s.script && !s.net && (s.pv || wort(s.url))) return "Vorschau aus den Seitendaten"; }
    if (s.el) { boolean klein = s.area >= 0 && s.area < 0.08, viele = s.gr >= 3; if (klein || viele) { int z = (klein ? 1 : 0) + (viele ? 1 : 0) + (s.bg || s.mu && s.lo ? 1 : 0) + (s.secs > 0 && s.secs < 15 ? 1 : 0) + (wort(s.url) ? 1 : 0) - (s.secs >= 90 && !klein ? 1 : 0); if (z >= 2) return "Vorschauclip"; } }
    return "";
  }
  static boolean weg(Scanner sc, Probe.Src s) { return grund(sc, s).length() > 0; }
  private static String muster(String u) { int q = u.indexOf('?'); return (q < 0 ? u : u.substring(0, q)).replaceAll("\\d+", "#"); }
}
