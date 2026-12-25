package app.monete.core;

/** Trova il bordo esterno della moneta cercando il cerchio con i contorni radiali piu' netti. */
public final class CoinFinder {
    private static final int N = 72;
    private static final float[] C = new float[N], S = new float[N];
    static { for (int i = 0; i < N; i++) { C[i] = (float) Math.cos(2 * Math.PI * i / N); S[i] = (float) Math.sin(2 * Math.PI * i / N); } }

    private static final class Field {
        final Img gx, gy; final float ref;
        Field(Img g) {
            gx = new Img(g.w, g.h); gy = new Img(g.w, g.h);
            double s = 0;
            for (int y = 1; y < g.h - 1; y++) for (int x = 1; x < g.w - 1; x++) {
                int i = y * g.w + x;
                gx.p[i] = g.p[i + 1] - g.p[i - 1]; gy.p[i] = g.p[i + g.w] - g.p[i - g.w];
                s += Math.sqrt(gx.p[i] * gx.p[i] + gy.p[i] * gy.p[i]);
            }
            ref = Math.max(.004f, (float) (s / g.p.length));
        }
        /** Quota del cerchio che cade su un contorno perpendicolare al raggio, con bonus se il verso e' lo stesso ovunque. */
        float score(float cx, float cy, float r) {
            float sum = 0, sign = 0; int in = 0;
            for (int i = 0; i < N; i++) {
                float x = cx + r * C[i], y = cy + r * S[i];
                if (x < 1 || y < 1 || x > gx.w - 2 || y > gx.h - 2) continue;
                in++;
                float a = gx.at(x, y), b = gy.at(x, y), rad = a * C[i] + b * S[i], tan = Math.abs(b * C[i] - a * S[i]);
                float e = Math.max(0, Math.abs(rad) - .6f * tan) / (3 * ref);
                e = e > 1 ? 1 : e;
                sum += e; sign += rad > 0 ? e : -e;
            }
            if (in < N * 3 / 4) return 0;
            return (sum * .6f + Math.abs(sign) * .4f) / N;
        }
    }

    /** prior: cerchio atteso (guida della fotocamera) oppure null per cercare ovunque. */
    public static Circle find(Img src, Circle prior) {
        Img s = src.maxSide(240);
        float k = (float) src.w / s.w;
        Field f = new Field(s.blur(1));
        int m = Math.min(s.w, s.h);
        float x0 = 0, x1 = s.w, y0 = 0, y1 = s.h, r0 = m * .16f, r1 = m * .56f;
        if (prior != null) {
            Circle q = prior.scale(1 / k);
            x0 = q.x - q.r * .35f; x1 = q.x + q.r * .35f; y0 = q.y - q.r * .35f; y1 = q.y + q.r * .35f; r0 = q.r * .55f; r1 = q.r * 1.25f;
        }
        float bx = s.w / 2f, by = s.h / 2f, br = m * .4f, best = -1;
        for (float r = r0; r <= r1; r += 2.5f) for (float y = Math.max(y0, r * .8f); y <= Math.min(y1, s.h - r * .8f); y += 3)
            for (float x = Math.max(x0, r * .8f); x <= Math.min(x1, s.w - r * .8f); x += 3) {
                // tra cerchi concentrici preferisce il piu' grande: l'anello interno non e' il bordo
                float v = f.score(x, y, r) * (.8f + .2f * r / r1);
                if (v > best) { best = v; bx = x; by = y; br = r; }
            }
        // un cerchio concentrico piu' grande e quasi altrettanto netto e' il vero bordo
        float base = f.score(bx, by, br);
        for (float r = br * 1.06f; r <= Math.min(r1, br * 1.7f); r += 1)
            for (float dy = -4; dy <= 4; dy += 2) for (float dx = -4; dx <= 4; dx += 2) {
                float v = f.score(bx + dx, by + dy, r);
                if (v > base * .72f && v > .33f) { bx += dx; by += dy; br = r; base = Math.max(v, base * .9f); }
            }
        Circle c = refine(f, new Circle(bx, by, br, 0), 2f, .5f);
        // rifinitura a risoluzione doppia
        Img s2 = src.maxSide(560);
        float k2 = (float) src.w / s2.w;
        Field f2 = new Field(s2.blur(1));
        c = refine(f2, c.scale(k / k2), 2f, .25f);
        return c.scale(k2);
    }

    private static Circle refine(Field f, Circle c, float step, float min) {
        float x = c.x, y = c.y, r = c.r, b = f.score(x, y, r);
        while (step >= min) {
            boolean mv = false;
            for (int i = 0; i < 26; i++) {
                int t = i < 13 ? i : i + 1;
                float nx = x + (t % 3 - 1) * step, ny = y + (t / 3 % 3 - 1) * step, nr = r + (t / 9 - 1) * step, v = f.score(nx, ny, nr);
                if (v > b + 1e-5f) { b = v; x = nx; y = ny; r = nr; mv = true; break; }
            }
            if (!mv) step /= 2;
        }
        return new Circle(x, y, r, b);
    }
}
