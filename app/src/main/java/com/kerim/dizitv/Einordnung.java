package com.kerim.dizitv;
import java.util.regex.Pattern;
/** Ordnet gefundene Quellen ein: Vorschauclips, Hintergrundanimationen, Streamteile und einzelne Aufloesungen sind nicht das Hauptvideo. Veraendert nichts an den Quellen selbst. */
class Einordnung {
  private static final Pattern WORT = Pattern.compile("preview|vorschau|thumb|hover|sprite|storyboard|teaser|onizleme|animated|loop", 2);
  /** Grund, warum eine Quelle nur unter "Alle Medienquellen" steht, sonst "". Die Laenge allein reicht nie. */
  static String grund(Scanner sc, Probe.Src s) {
    if (s.kind == Probe.PAGE || s.kind == Probe.BOTH) return ""; if (s.ad) return "Werbung"; if (s.kind == Probe.BLOB) return "Adresse nur innerhalb der Webseite";
    for (Probe.Src m : sc.all.values()) if (m != s && m.ok && m.kids != null && m.kids.containsKey(s.url)) return "Einzelne Aufl\u00f6sung eines anderen Eintrags";
    if (s.kind == Probe.FILE && !s.el) { String p = muster(s.url); int n = 0; for (Probe.Src x : sc.all.values()) if (x.kind == Probe.FILE && !x.el && !x.script && muster(x.url).equals(p)) n++; if (!s.script && n >= 3) return "Streamteil"; if (s.script && !s.net && (s.pv || WORT.matcher(s.url).find())) return "Vorschau aus den Seitendaten"; }
    if (s.el) { boolean klein = s.area >= 0 && s.area < 0.08, viele = s.gr >= 3; if (klein || viele) { int z = (klein ? 1 : 0) + (viele ? 1 : 0) + (s.bg || s.mu && s.lo ? 1 : 0) + (s.secs > 0 && s.secs < 15 ? 1 : 0) + (WORT.matcher(s.url).find() ? 1 : 0); if (z >= 2) return "Vorschauclip"; } }
    return "";
  }
  static boolean weg(Scanner sc, Probe.Src s) { return grund(sc, s).length() > 0; }
  private static String muster(String u) { int q = u.indexOf('?'); return (q < 0 ? u : u.substring(0, q)).replaceAll("\\d+", "#"); }
}
