package app.monete.core;

/** Impronta del disegno in coordinate polari: ruotare la moneta equivale a far scorrere le colonne. */
public final class Desc {
    public static final int A = 180, R = 22, LEN = A * R;
    static final int SIZE = 256;
    static final float COIN = 122;
    private static final float[] W = new float[R];
    static { float s = 0; for (int r = 0; r < R; r++) s += W[r] = rad(r); for (int r = 0; r < R; r++) W[r] /= s; }
    private static float rad(int r) { return .12f + .82f * r / (R - 1); }

    public static Img edges(Img src, Circle c, float deg) {
        return src.crop(c, SIZE, COIN, deg).localNorm(9).blur(1).grad().blur(2);
    }

    public static float[] of(Img src, Circle c) { return of(edges(src, c, 0)); }

    static float[] of(Img e) {
        float[] d = new float[LEN];
        float m = (SIZE - 1) / 2f;
        for (int r = 0; r < R; r++) {
            float q = rad(r) * COIN, mean = 0, n = 0;
            for (int a = 0; a < A; a++) {
                double t = 2 * Math.PI * a / A;
                float v = (float) Math.sqrt(e.at(m + q * (float) Math.sin(t), m - q * (float) Math.cos(t)));
                d[r * A + a] = v; mean += v;
            }
            mean /= A;
            for (int a = 0; a < A; a++) { d[r * A + a] -= mean; n += d[r * A + a] * d[r * A + a]; }
            // gli anelli quasi vuoti pesano poco invece di amplificare il rumore
            n = 1f / (float) Math.sqrt(n + .35f);
            for (int a = 0; a < A; a++) d[r * A + a] *= n;
        }
        return d;
    }

    /** Confronta la foto con tutti i riferimenti, usando tutti i processori. */
    public static Match[] matchAll(float[] photo, java.util.List<float[]> refs) {
        Match[] o = new Match[refs.size()];
        java.util.stream.IntStream.range(0, o.length).parallel().forEach(i -> o[i] = match(photo, refs.get(i)));
        return o;
    }

    public static final class Match { public float score, deg; }

    /** deg = di quanti gradi in senso orario la foto e' ruotata rispetto al riferimento. */
    public static Match match(float[] photo, float[] ref) {
        float[] c = new float[A];
        for (int r = 0; r < R; r++) {
            int b = r * A;
            float w = W[r];
            for (int s = 0; s < A; s++) {
                float v = 0;
                int n = A - s;
                for (int a = 0; a < n; a++) v += ref[b + a] * photo[b + a + s];
                for (int a = n; a < A; a++) v += ref[b + a] * photo[b + a + s - A];
                c[s] += w * v;
            }
        }
        int k = 0;
        for (int s = 1; s < A; s++) if (c[s] > c[k]) k = s;
        float l = c[(k + A - 1) % A], h = c[(k + 1) % A], den = l - 2 * c[k] + h, off = den < -1e-9f ? .5f * (l - h) / den : 0;
        Match m = new Match();
        m.score = c[k];
        m.deg = norm((k + off) * 360f / A);
        return m;
    }

    /** Porta un angolo tra -180 e 180. */
    public static float norm(float d) { d %= 360; if (d > 180) d -= 360; if (d <= -180) d += 360; return d; }
}
