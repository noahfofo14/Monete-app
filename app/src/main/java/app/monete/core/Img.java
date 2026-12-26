package app.monete.core;

/** Immagine in scala di grigi, valori 0..1. */
public final class Img {
    public final int w, h;
    public final float[] p;

    public Img(int w, int h) { this(w, h, new float[w * h]); }
    public Img(int w, int h, float[] p) { this.w = w; this.h = h; this.p = p; }

    public static Img fromArgb(int[] px, int w, int h) {
        Img o = new Img(w, h);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            o.p[i] = (((c >> 16) & 255) * .299f + ((c >> 8) & 255) * .587f + (c & 255) * .114f) / 255f;
        }
        return o;
    }

    public float at(float x, float y) {
        if (x < 0) x = 0; else if (x > w - 1.001f) x = w - 1.001f;
        if (y < 0) y = 0; else if (y > h - 1.001f) y = h - 1.001f;
        int xi = (int) x, yi = (int) y;
        float fx = x - xi, fy = y - yi;
        int i = yi * w + xi, r = xi + 1 < w ? 1 : 0, d = yi + 1 < h ? w : 0;
        return (p[i] * (1 - fx) + p[i + r] * fx) * (1 - fy) + (p[i + d] * (1 - fx) + p[i + d + r] * fx) * fy;
    }

    /** Riduce facendo la media, cosi' i dettagli fini non creano disturbo. */
    public Img resize(int nw, int nh) {
        Img o = new Img(nw, nh);
        float sx = (float) w / nw, sy = (float) h / nh;
        int kx = Math.max(1, Math.round(sx)), ky = Math.max(1, Math.round(sy));
        for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) {
            float s = 0;
            for (int j = 0; j < ky; j++) for (int i = 0; i < kx; i++)
                s += at((x + (i + .5f) / kx) * sx - .5f, (y + (j + .5f) / ky) * sy - .5f);
            o.p[y * nw + x] = s / (kx * ky);
        }
        return o;
    }

    public Img maxSide(int m) {
        int s = Math.max(w, h);
        if (s <= m) return this;
        return resize(Math.max(1, w * m / s), Math.max(1, h * m / s));
    }

    /** Aggiunge un margine del colore degli angoli: serve quando la moneta tocca i bordi dell'immagine. */
    public Img pad(int m) {
        Img o = new Img(w + 2 * m, h + 2 * m);
        float c = (p[0] + p[w - 1] + p[(h - 1) * w] + p[h * w - 1]) / 4;
        java.util.Arrays.fill(o.p, c);
        for (int y = 0; y < h; y++) System.arraycopy(p, y * w, o.p, (y + m) * o.w + m, w);
        return o;
    }

    /** Sfocatura quasi gaussiana: tre medie mobili. */
    public Img blur(float sigma) {
        int r = Math.max(1, Math.round(sigma));
        Img a = this;
        for (int k = 0; k < 3; k++) a = a.box(r, true).box(r, false);
        return a;
    }

    private Img box(int r, boolean hor) {
        Img o = new Img(w, h);
        int n = hor ? w : h, m = hor ? h : w, st = hor ? 1 : w, ln = hor ? w : 1;
        float k = 1f / (2 * r + 1);
        for (int j = 0; j < m; j++) {
            int b = j * ln;
            float s = 0;
            for (int i = -r; i <= r; i++) s += p[b + clamp(i, n) * st];
            for (int i = 0; i < n; i++) {
                o.p[b + i * st] = s * k;
                s += p[b + clamp(i + r + 1, n) * st] - p[b + clamp(i - r, n) * st];
            }
        }
        return o;
    }

    private static int clamp(int i, int n) { return i < 0 ? 0 : i >= n ? n - 1 : i; }

    /** Ritaglio quadrato centrato sulla moneta, raddrizzando una foto ruotata di deg gradi in senso orario. */
    public Img crop(Circle c, int size, float coinR, float deg) {
        Img o = new Img(size, size);
        double a = Math.toRadians(deg);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a), k = c.r / coinR, m = (size - 1) / 2f;
        int ss = Math.max(1, Math.min(4, Math.round(k)));
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            float s = 0;
            for (int j = 0; j < ss; j++) for (int i = 0; i < ss; i++) {
                float dx = (x - m + (i + .5f) / ss - .5f) * k, dy = (y - m + (j + .5f) / ss - .5f) * k;
                s += at(c.x + dx * cos - dy * sin, c.y + dx * sin + dy * cos);
            }
            o.p[y * size + x] = s / (ss * ss);
        }
        return o;
    }

    /** Toglie le differenze di luce: resta il disegno. */
    public Img localNorm(float sigma) {
        Img m = blur(sigma), sq = new Img(w, h);
        for (int i = 0; i < p.length; i++) { float d = p[i] - m.p[i]; sq.p[i] = d * d; }
        Img v = sq.blur(sigma), o = new Img(w, h);
        for (int i = 0; i < p.length; i++) o.p[i] = (p[i] - m.p[i]) / (float) Math.sqrt(v.p[i] + 4e-4f);
        return o;
    }

    public Img grad() {
        Img o = new Img(w, h);
        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) {
            int i = y * w + x;
            float gx = p[i + 1] - p[i - 1], gy = p[i + w] - p[i - w];
            o.p[i] = (float) Math.sqrt(gx * gx + gy * gy);
        }
        return o;
    }
}
