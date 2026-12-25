package app.monete.core;

import java.util.*;

/** Unisce i punteggi dei due lati in una classifica di tipi. */
public final class Fusion {
    /** Un tipo con i suoi riferimenti: indici nella lista dei riferimenti, divisi per lato (X = lato ignoto). */
    public static final class Type {
        public final String id; public final int[] o, r, x;
        public Type(String id, int[] o, int[] r, int[] x) { this.id = id; this.o = o; this.r = r; this.x = x; }
    }
    public static final class Cand { public Type type; public float score; public int refA = -1, refB = -1; public boolean swapped; }

    /** Media robusta e scarto dei punteggi: rende confrontabili foto diverse. */
    public static float[] z(float[] s) {
        float[] t = s.clone();
        Arrays.sort(t);
        int n = t.length;
        if (n == 0) return t;
        float med = t[n / 2], q = Math.max(1e-4f, (t[(int) (n * .84f)] - med)), k;
        float[] o = new float[n];
        for (int i = 0; i < n; i++) { k = (s[i] - med) / q; o[i] = Math.max(-3, k); }
        return o;
    }

    private static int best(float[] z, int[] idx) { int b = -1; for (int i : idx) if (b < 0 || z[i] > z[b]) b = i; return b; }
    private static float val(float[] z, int i) { return i < 0 ? 0 : z[i]; }

    /** a e b: punteggi (gia' normalizzati) delle due foto contro ogni riferimento; b puo' mancare. */
    public static List<Cand> rank(List<Type> types, float[] a, float[] b, float[] bonus) {
        List<Cand> out = new ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            Type t = types.get(i);
            if (t.o.length + t.r.length + t.x.length == 0) continue;
            Cand c = new Cand(); c.type = t; c.score = -99;
            for (int sw = 0; sw < (b == null ? 1 : 2); sw++) {
                float[] f = sw == 0 ? a : b, g = sw == 0 ? b : a;
                if (b == null) {
                    int k = best(a, t.o), r = best(a, t.r), x = best(a, t.x);
                    int w = k; if (r >= 0 && (w < 0 || a[r] > a[w])) w = r; if (x >= 0 && (w < 0 || a[x] > a[w])) w = x;
                    c.score = a[w]; c.refA = w; c.swapped = w == r && w != k;
                } else {
                    int k = best(f, t.o), r = best(g, t.r), xk = k < 0 ? best(f, t.x) : -1, xr = r < 0 ? best(g, t.x) : -1;
                    int u = k >= 0 ? k : xk, v = r >= 0 ? r : xr;
                    if (u >= 0 && u == v) { if (f[u] >= g[v]) v = -1; else u = -1; }
                    float s = (val(f, u) + val(g, v)) / (u >= 0 && v >= 0 ? 1.6f : 1.15f);
                    if (s > c.score) { c.score = s; c.swapped = sw == 1; c.refA = sw == 0 ? u : v; c.refB = sw == 0 ? v : u; }
                }
            }
            if (bonus != null) c.score += bonus[i];
            out.add(c);
        }
        out.sort((p, q) -> Float.compare(q.score, p.score));
        return out;
    }

    /** 2 = alta, 1 = media, 0 = bassa. */
    public static int confidence(List<Cand> l) {
        if (l.isEmpty()) return 0;
        float s = l.get(0).score, d = l.size() > 1 ? s - l.get(1).score : s;
        return s > 4.5f && d > 1.1f ? 2 : s > 3f && d > .45f ? 1 : 0;
    }
}
