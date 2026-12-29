package com.kerim.dizitv;
import java.util.Arrays;
/** Ton-Abdruck: 20 Kennzahlen je Sekunde aus der Tonhoehenverteilung. Reines Java, wird getestet. Aus den Zahlen laesst sich kein Ton zuruckgewinnen. */
class Abdruck {
  static final int SR = 12000, N = 4096, HOP = 600, PRO_S = 20, B = 33;
  /** Mittlere Bitfehler: unter GLEICH ist es dieselbe Aufnahme. Zufall liegt bei 0,5, dieselbe Musik in anderer Fassung bei 0,28. */
  static final float GLEICH = 0.22f;
  /** Kuerzestes Logo, das noch gelernt wird. */ static final int KURZ = 2 * PRO_S;
  static final int MIN = 15 * PRO_S, MAX = 240 * PRO_S;
  interface Ziel { void zahl(double ms, int wert); }
  private final Ziel ziel; private final float[] ring = new float[N], re = new float[N], im = new float[N]; private static final float[] FEN = new float[N], CO = new float[N / 2], SI = new float[N / 2]; private static final int[] KANTE = new int[B + 1];
  static { for (int i = 0; i < N; i++) FEN[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N - 1))); for (int i = 0; i < N / 2; i++) { CO[i] = (float) Math.cos(2 * Math.PI * i / N); SI[i] = (float) Math.sin(2 * Math.PI * i / N); } for (int i = 0; i <= B; i++) KANTE[i] = (int) Math.ceil(300 * Math.pow(10, i / (double) B) * N / SR); }
  private int voll, seit; private double anfang; private long raus; private float[] vor1, vor2; /** Je Folge anders, sonst waere Stille am Anfang zweier Folgen "gleich". */ private int zufall = (int) System.nanoTime() * 31 + System.identityHashCode(this);
  Abdruck(Ziel z) { ziel = z; }
  /** Neuer Abschnitt ab dieser Stelle (Beginn oder nach dem Spulen). */
  void neu(double ms) { anfang = ms; voll = 0; seit = 0; raus = 0; vor1 = vor2 = null; }
  /** Ein Tonwert mit 12000 Hz, einkanalig. */
  void ton(float x) { ring[(int) (raus++ % N)] = x; if (voll < N) voll++; if (++seit < HOP || voll < N) return; seit = 0; rechne(); }
  private void rechne() {
    int o = (int) (raus % N); float laut = 0; for (int i = 0; i < N; i++) { float x = ring[(o + i) % N]; laut += x * x; int j = Integer.reverse(i) >>> 20; re[j] = x * FEN[i]; im[j] = 0; } fft(re, im);
    float[] d = new float[B - 1]; float alt = 0; for (int b = 0; b < B; b++) { float s = 0; for (int i = KANTE[b]; i < KANTE[b + 1]; i++) s += re[i] * re[i] + im[i] * im[i]; if (b > 0) d[b - 1] = alt - s; alt = s; }
    double ms = anfang + (raus - N) * 1000.0 / SR; int w = 0; if (laut / N < 36) { zufall = zufall * 1103515245 + 12345; w = zufall ^ (zufall << 13); } /* Stille passt zu nichts */ else if (vor2 != null) for (int b = 0; b < B - 1; b++) if (d[b] - vor2[b] > 0) w |= 1 << b;
    vor2 = vor1; vor1 = d; ziel.zahl(ms, w);
  }
  private static void fft(float[] re, float[] im) { for (int l = 2; l <= N; l <<= 1) { int h = l / 2, st = N / l; for (int i = 0; i < N; i += l) for (int j = 0, k = 0; j < h; j++, k += st) { int a = i + j, b = a + h; float r = re[b] * CO[k] + im[b] * SI[k], m = im[b] * CO[k] - re[b] * SI[k]; re[b] = re[a] - r; im[b] = im[a] - m; re[a] += r; im[a] += m; } } }

  /** Laengstes gemeinsames Stueck zweier Folgen: {von a, von b, Laenge} in Kennzahlen, oder null. 0 = nicht gehoert. */
  static int[] gemeinsam(int[] a, int[] b) {
    float best = 0; int bl = 0; int[] r = null;
    // Grob: jede dritte Zahl, an jeder Verschiebung das beste Stueck suchen
    for (int lag = -(b.length - MIN); lag <= a.length - MIN; lag++) { int i0 = Math.max(0, lag), i1 = Math.min(a.length, b.length + lag); int s = 0, top = 0; for (int i = i0; i < i1; i += 3) { int x = a[i], y = b[i - lag]; s += x == 0 || y == 0 ? -4 : 8 - Integer.bitCount(x ^ y); if (s < 0) s = 0; else if (s > top) top = s; } if (top > best) { best = top; bl = lag; } }
    // Fein: genaue Grenzen
    for (int lag = bl - 1; lag <= bl + 1; lag++) { int i0 = Math.max(0, lag), i1 = Math.min(a.length, b.length + lag), s = 0, von = i0; for (int i = i0; i < i1; i++) { int x = a[i], y = b[i - lag]; s += x == 0 || y == 0 ? -8 : 8 - Integer.bitCount(x ^ y); if (s <= 0) { s = 0; von = i + 1; } else if (r == null || s > r[3]) r = new int[]{von, von - lag, i + 1 - von, s}; } }
    if (r == null || r[2] < MIN || r[2] > MAX) return null; int f = 0; for (int i = 0; i < r[2]; i++) f += Integer.bitCount(a[r[0] + i] ^ b[r[1] + i]); return f < GLEICH * 32 * r[2] ? new int[]{r[0], r[1], r[2]} : null;
  }

  /** Weiteres gemeinsames Stueck (Sponsor, Logo), 2 bis 60 s: entweder im gleichen Abstand zum Intro oder bei beiden Folgen in der ersten Minute. */
  static int[] weitere(int[] a, int[] b, int[] intro) {
    int[] r = null; for (int teil = 0; teil < 2; teil++) { if (teil == 0 && intro == null) continue; int von = teil == 0 ? Math.max(0, intro[0] - 120 * PRO_S) : 0, bis = Math.min(a.length, teil == 0 ? intro[0] + intro[2] + 60 * PRO_S : 90 * PRO_S), l0 = teil == 0 ? intro[0] - intro[1] - 60 : -60 * PRO_S, l1 = teil == 0 ? intro[0] - intro[1] + 60 : 60 * PRO_S;
      for (int lag = l0; lag <= l1; lag++) { int s = 0, start = von; for (int i = von; i < bis; i++) { int j = i - lag; boolean weg = j < 0 || j >= b.length || intro != null && (i >= intro[0] - 10 && i < intro[0] + intro[2] + 10 || j >= intro[1] - 10 && j < intro[1] + intro[2] + 10) || teil == 1 && j >= 90 * PRO_S; if (weg) { s = 0; start = i + 1; continue; } int x = a[i], y = b[j]; s += x == 0 || y == 0 ? -8 : 8 - Integer.bitCount(x ^ y); if (s <= 0) { s = 0; start = i + 1; } else if (r == null || s > r[3]) r = new int[]{start, start - lag, i + 1 - start, s}; } } }
    if (r == null || r[2] < KURZ || r[2] > 60 * PRO_S) return null; int f = 0; for (int i = 0; i < r[2]; i++) f += Integer.bitCount(a[r[0] + i] ^ b[r[1] + i]); return f < 0.18f * 32 * r[2] ? new int[]{r[0], r[1], r[2]} : null;
  }

  /** Sucht das gelernte Intro in den letzten Sekunden des laufenden Tons. */
  static class Sucher {
    private final int W; private final int[] m, letzte; private int n; private int treffer = -1, folge;
    /** Kurze Muster: kleineres Fenster, dafuer strenger. */ private final float grenze; Sucher(int[] muster) { this(muster, 60); } Sucher(int[] muster, int fenster) { m = muster; W = Math.max(30, Math.min(fenster, muster.length - 10)); letzte = new int[W]; grenze = W < 60 ? 0.17f : GLEICH; }
    void neu() { n = 0; folge = 0; }
    /** Naechste Kennzahl; Rueckgabe: Stelle im Intro, sobald es sicher ist, sonst -1. */
    int zahl(int w) {
      letzte[n++ % W] = w; if (n < W || n % 5 != 0) return -1; int best = 1 << 30, at = -1;
      for (int p = 0; p + W <= m.length; p++) { int f = 0; for (int i = 0; i < W && f < best; i += 2) f += Integer.bitCount(m[p + i] ^ letzte[(n + i) % W]); if (f < best) { best = f; at = p; } }
      if (best >= grenze * 32 * W / 2) { folge = 0; return -1; } folge = folge > 0 && Math.abs(at - treffer - 5) <= 2 ? folge + 1 : 1; treffer = at;
      // Mitten im Intro, obwohl der Anfang zu hoeren gewesen waere: Titelmusik, die spaeter in der Folge vorkommt
      if (at + W > 20 * PRO_S && n > at + W + 5 * PRO_S) return -1; return folge >= 2 ? at + W : -1;
    }
  }
}
