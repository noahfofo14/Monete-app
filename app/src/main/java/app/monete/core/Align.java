package app.monete.core;

/** Misura quanto il disegno e' spostato rispetto al bordo, confrontandolo con il riferimento. */
public final class Align {
    /** Spostamento in frazioni del raggio, e bonta' dell'allineamento (0..1). */
    public static final class Offset { public float dx, dy, dist, score; }

    public static Offset offset(Img photo, Circle pc, Img ref, Circle rc, float deg) {
        Img a = Desc.edges(photo, pc, deg).resize(128, 128), b = Desc.edges(ref, rc, 0).resize(128, 128);
        float bx = 0, by = 0, bk = 1, best = -2;
        for (float k = .94f; k <= 1.061f; k += .03f) for (int y = -12; y <= 12; y += 2) for (int x = -12; x <= 12; x += 2) {
            float v = ncc(a, b, x, y, k, 2);
            if (v > best) { best = v; bx = x; by = y; bk = k; }
        }
        best = ncc(a, b, bx, by, bk, 1);
        for (float st = 1; st >= .25f; st /= 2) {
            boolean mv = true;
            while (mv) {
                mv = false;
                float[][] q = {{st, 0, 0}, {-st, 0, 0}, {0, st, 0}, {0, -st, 0}, {0, 0, .01f * st}, {0, 0, -.01f * st}};
                for (float[] d : q) {
                    float v = ncc(a, b, bx + d[0], by + d[1], bk + d[2], 1);
                    if (v > best + 1e-5f) { best = v; bx += d[0]; by += d[1]; bk += d[2]; mv = true; break; }
                }
            }
        }
        Offset o = new Offset();
        float r = Desc.COIN / 2;
        o.dx = bx / r; o.dy = by / r; o.dist = (float) Math.hypot(o.dx, o.dy); o.score = best;
        return o;
    }

    /** Confronta il disegno interno, lasciando fuori il bordo che altrimenti "tirerebbe" verso il centro. */
    private static float ncc(Img a, Img b, float dx, float dy, float k, int st) {
        float m = 63.5f, lim = Desc.COIN / 2 * .74f;
        double sa = 0, sb = 0, aa = 0, bb = 0, ab = 0; int n = 0;
        for (int y = 14; y < 114; y += st) for (int x = 14; x < 114; x += st) {
            float ux = x - m, uy = y - m;
            if (ux * ux + uy * uy > lim * lim) continue;
            float p = a.at(m + ux * k + dx, m + uy * k + dy), q = b.p[y * 128 + x];
            sa += p; sb += q; aa += p * p; bb += q * q; ab += p * q; n++;
        }
        double va = aa - sa * sa / n, vb = bb - sb * sb / n;
        return (float) ((ab - sa * sb / n) / Math.sqrt(Math.max(1e-9, va * vb)));
    }
}
