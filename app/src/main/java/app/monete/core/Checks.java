package app.monete.core;

/** Controlli sulla foto e sull'orientamento dei due lati. */
public final class Checks {
    /** Nitidezza del disegno dentro la moneta: sotto BLUR la foto e' mossa o sfocata. */
    public static final float BLUR = .02f;
    public static float sharpness(Img src, Circle c) {
        Img g = src.crop(c, 256, 122, 0), b = g.blur(2);
        double s = 0, t = 0; int n = 0;
        for (int y = 40; y < 216; y++) for (int x = 40; x < 216; x++) {
            float d = g.p[y * 256 + x] - b.p[y * 256 + x], e = b.p[y * 256 + x];
            s += Math.abs(d); t += e; n++;
        }
        return (float) (s / n / Math.max(.05, t / n)) * 4;
    }

    /** Quota della moneta bruciata dal riflesso. */
    public static float glare(Img src, Circle c) {
        Img g = src.crop(c, 128, 62, 0);
        int k = 0, n = 0;
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            float dx = x - 63.5f, dy = y - 63.5f;
            if (dx * dx + dy * dy > 58 * 58) continue;
            n++; if (g.p[y * 128 + x] > .97f) k++;
        }
        return (float) k / n;
    }

    /**
     * Rotazione anomala tra i due lati, con la moneta girata come la pagina di un libro.
     * medal = true se dritto e rovescio devono risultare entrambi dritti (euro), false se il rovescio e' capovolto (lire).
     */
    public static float axis(float degFront, float degBack, boolean medal) {
        return Desc.norm(degFront + degBack - (medal ? 0 : 180));
    }
}
