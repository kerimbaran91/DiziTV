package com.kerim.dizitv;
import java.util.*;
/** Stille am Anfang darf nicht als gemeinsames Stueck gelten; Intro bleibt genau. */
class S {
  static int[] folge(long saat, int stille, int szene) { List<Integer> l = new ArrayList<>(); Abdruck a = new Abdruck((ms, w) -> l.add(w == 0 ? 1 : w)); a.neu(0); for (int i = 0; i < stille * 12000; i++) a.ton(0); musik(a, saat, szene); musik(a, 99, 30); musik(a, saat + 50, 40); int[] r = new int[l.size()]; for (int i = 0; i < r.length; i++) r[i] = l.get(i); return r; }
  static void musik(Abdruck a, long saat, int s) { Random z = new Random(saat); for (int k = 0; k < s * 4; k++) { double[] f = new double[5]; for (int i = 0; i < 5; i++) f[i] = 320 + z.nextDouble() * 2500; for (int i = 0; i < 3000; i++) { double x = 0; for (double q : f) x += Math.sin(2 * Math.PI * q * i / 12000); a.ton((float) (x * 3000)); } } }
  public static void main(String[] a) { int[] A = folge(1, 20, 10), B = folge(2, 20, 25), C = folge(3, 20, 0); int[] g = Abdruck.gemeinsam(A, B); if (g == null || Math.abs(g[0] - 600) > 8 || Math.abs(g[1] - 900) > 8 || Math.abs(g[2] - 600) > 12) throw new RuntimeException("falsch: " + Arrays.toString(g)); Abdruck.Sucher s = new Abdruck.Sucher(Arrays.copyOfRange(A, g[0], g[0] + g[2])); for (int i = 0; i < C.length; i++) { int p = s.zahl(C[i]); if (p >= 0) { if (i < 400 || i > 500) throw new RuntimeException("erkannt bei " + i); System.out.println("OK Stille zaehlt nicht, erkannt nach " + (i - 400) / 20.0 + " s, Muster ab " + g[0] / 20.0); return; } } throw new RuntimeException("nicht erkannt"); }
}
