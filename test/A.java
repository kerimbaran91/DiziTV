package com.kerim.dizitv;
import java.io.*; import java.nio.*; import java.nio.file.*; import java.util.*;
/** Prueft Abdruck an echten Folgen: java A <Ordner mit *.bin> */
class A {
  static int[] lies(File f) throws Exception { ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(f.toPath())); int[] r = new int[b.remaining() / 4]; for (int i = 0; i < r.length; i++) r[i] = b.getInt(); return r; }
  static String z(int i) { return String.format("%d:%04.1f", i / 1200, i % 1200 / 20.0); }
  public static void main(String[] a) throws Exception {
    TreeMap<String,int[]> f = new TreeMap<>(); for (File x : new File(a[0]).listFiles()) if (x.getName().endsWith(".bin")) f.put(x.getName(), lies(x)); List<String> k = new ArrayList<>(f.keySet()); Random z = new Random(5);
    int gut = 0, alle = 0, falsch = 0, nix = 0; double maxLat = 0, sumLat = 0, maxEnde = 0; long t0 = System.nanoTime(); int paare = 0;
    for (int i = 0; i < k.size(); i++) for (int j = 0; j < i; j++) {
      int va = z.nextInt(6000), vb = z.nextInt(6000); int[] A = mit(f.get(k.get(i)), va), B = mit(f.get(k.get(j)), vb); long t = System.nanoTime(); int[] g = Abdruck.gemeinsam(A, B); paare++;
      if (i < 4) System.out.println(k.get(i) + " " + k.get(j) + " Szene davor " + z(va) + " / " + z(vb) + " -> " + (g == null ? "nichts" : z(g[0]) + " / " + z(g[1]) + " Laenge " + z(g[2])) + "  " + (System.nanoTime() - t) / 1000000 + " ms");
      if (g == null) { nix++; continue; } int[] m = Arrays.copyOfRange(A, g[0], g[0] + g[2]);
      for (int q = 0; q < k.size(); q++) if (q != i && q != j) { int v = z.nextInt(6000); int[] C = mit(f.get(k.get(q)), v); Abdruck.Sucher s = new Abdruck.Sucher(m); int tr = -1; for (int n = 0; n < C.length; n++) { int p = s.zahl(C[n]); if (p >= 0) { tr = n; double ende = (n + 1 - p + m.length) / 20.0, soll = (v + 2447) / 20.0; double lat = (n - v) / 20.0; alle++; if (Math.abs(ende - soll) < 1.5 && lat > 0 && lat < 12) { gut++; sumLat += lat; maxLat = Math.max(maxLat, lat); maxEnde = Math.max(maxEnde, Math.abs(ende - soll)); } else { falsch++; System.out.println("falsch " + k.get(q) + " bei " + z(n) + " Szene " + z(v) + " Stelle " + z(p)); } break; } } if (tr < 0) { alle++; System.out.println("nicht erkannt " + k.get(q)); }
        // ohne Intro: nur der Rest der Folge
        s = new Abdruck.Sucher(m); int[] R = f.get(k.get(q)); for (int n = 2700; n < R.length; n++) { int p = s.zahl(R[n]); if (p >= 0) { if (a.length > 1) System.out.println("Fehlalarm " + k.get(q) + " bei " + z(n) + " Stelle " + z(p)); falsch++; break; } } } }
    System.out.printf("Paare %d, ohne Ergebnis %d; erkannt %d von %d, falsch %d; nach %.1f s (hoechstens %.1f), Ende hoechstens %.1f s daneben%n", paare, nix, gut, alle, falsch, sumLat / gut, maxLat, maxEnde);
  }
  /** Szene davor: Stueck aus der Mitte der Folge vor den Anfang setzen. */
  static int[] mit(int[] x, int v) { int[] r = new int[Math.min(18000, x.length + v)]; System.arraycopy(x, 5000, r, 0, v); System.arraycopy(x, 0, r, v, r.length - v); return r; }
}
