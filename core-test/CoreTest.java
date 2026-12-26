import app.monete.core.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

/** Prove del motore con monete disegnate al computer: geometria e lettura dei dati, non l'aspetto di monete vere. */
public class CoreTest {
    static int fail = 0;
    static void check(boolean ok, String m) { System.out.println((ok ? "  ok  " : "  KO  ") + m); if (!ok) fail++; }
    static final String[] W = {"REPVBBLICA ITALIANA", "HELVETIA", "CONFOEDERATIO", "ESPAÑA", "ÖSTERREICH", "SUOMI FINLAND", "LIBERTE EGALITE", "EESTI", "SLOVENIJA", "PORTUGAL", "MALTA", "EIRE"};

    /** Mappa delle altezze di un lato, dritta. off = spostamento del disegno rispetto al bordo. */
    static float[] height(int seed, int S, double ox, double oy, double extraRot) {
        Random r = new Random(seed * 7919L);
        BufferedImage b = new BufferedImage(S, S, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(60, 60, 60)); g.fillRect(0, 0, S, S);
        double c = S / 2., R = S * .48;
        g.translate(c + ox * R, c + oy * R); g.rotate(extraRot);
        g.setColor(new Color(150, 150, 150));
        String w = W[r.nextInt(W.length)] + " " + (1950 + r.nextInt(70));
        g.setFont(new Font("SansSerif", Font.BOLD, (int) (R * .15)));
        double st = r.nextDouble() * 6.28, step = .16 + r.nextDouble() * .03;
        for (char ch : w.toCharArray()) { AffineTransform t = g.getTransform(); g.rotate(st); g.drawString("" + ch, (float) (-R * .05), (float) (-R * .76)); g.setTransform(t); st += step; }
        for (int i = 0; i < 9; i++) {
            double x = (r.nextDouble() - .5) * R * .9, y = (r.nextDouble() - .5) * R * .9, a = R * (.1 + r.nextDouble() * .32), d = R * (.08 + r.nextDouble() * .3);
            int v = 90 + r.nextInt(130); g.setColor(new Color(v, v, v)); AffineTransform t = g.getTransform(); g.translate(x, y); g.rotate(r.nextDouble() * 6.28);
            Shape s = r.nextBoolean() ? new Ellipse2D.Double(-a / 2, -d / 2, a, d) : new Rectangle2D.Double(-a / 2, -d / 2, a, d * .6);
            if (r.nextInt(3) == 0) { g.setStroke(new BasicStroke((float) (R * .03))); g.draw(s); } else g.fill(s);
            g.setTransform(t);
        }
        g.dispose();
        float[] h = new float[S * S]; int[] px = b.getRaster().getPixels(0, 0, S, S, (int[]) null);
        for (int i = 0; i < h.length; i++) h[i] = px[i] / 255f;
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) { double d = Math.hypot(x - c, y - c); if (d > R * .93 && d < R) h[y * S + x] = .75f; }
        return new Img(S, S, h).blur(S / 256f).p;
    }

    static Img ref(int seed) {
        int S = 400; float[] h = height(seed, S, 0, 0, 0); Img o = new Img(S + 40, S + 40); Arrays.fill(o.p, 1f);
        for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) if (Math.hypot(x - 200, y - 200) < S * .48) o.p[(y + 20) * 440 + x + 20] = shade(h, S, x, y, -.7, -.7, .55);
        return o;
    }
    static float shade(float[] h, int S, int x, int y, double lx, double ly, double base) {
        int x0 = Math.max(0, x - 1), x1 = Math.min(S - 1, x + 1), y0 = Math.max(0, y - 1), y1 = Math.min(S - 1, y + 1);
        double gx = h[y * S + x1] - h[y * S + x0], gy = h[y1 * S + x] - h[y0 * S + x];
        return (float) Math.max(0, Math.min(1, base + 1.6 * (-gx * lx - gy * ly)));
    }

    static double lastX, lastY, lastR;
    /** Foto simulata: luce da una direzione a caso, sfondo irregolare, usura, inclinazione, rumore. */
    static Img photo(int seed, double deg, Random q, double ox, double oy) {
        int S = 700, WW = 900, HH = 1100; float[] h = new Img(S, S, height(seed, S, ox, oy, 0)).blur(1.5f + q.nextFloat() * 2).p;
        double la = q.nextDouble() * 6.28, lx = Math.cos(la), ly = Math.sin(la), base = .35 + q.nextDouble() * .3, tilt = .97 + q.nextDouble() * .03;
        Img o = new Img(WW, HH); double bg = q.nextDouble() * .8 + .1, fx = q.nextDouble() * .05, fy = q.nextDouble() * .05;
        for (int y = 0; y < HH; y++) for (int x = 0; x < WW; x++) o.p[y * WW + x] = (float) (bg + .06 * Math.sin(x * fx + y * fy) + .02 * Math.sin(x * .4));
        double cx = lastX = WW / 2. + q.nextInt(80) - 40, cy = lastY = HH / 2. + q.nextInt(80) - 40, sc = .85 + q.nextDouble() * .25, R = lastR = S * .48 * sc, a = Math.toRadians(deg);
        Img hs = new Img(S, S); for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
            // la luce resta ferma mentre la moneta ruota
            hs.p[y * S + x] = shade(h, S, x, y, lx * Math.cos(a) + ly * Math.sin(a), -lx * Math.sin(a) + ly * Math.cos(a), base);
        }
        for (int y = 0; y < HH; y++) for (int x = 0; x < WW; x++) {
            double dx = x - cx, dy = (y - cy) / tilt; if (dx * dx + dy * dy > R * R) continue;
            double ux = (dx * Math.cos(a) + dy * Math.sin(a)) / sc, uy = (-dx * Math.sin(a) + dy * Math.cos(a)) / sc;
            o.p[y * WW + x] = hs.at((float) (S / 2. + ux), (float) (S / 2. + uy)) + (float) (.12 * dx / R * lx);
        }
        o = o.blur(1); for (int i = 0; i < o.p.length; i++) o.p[i] = Math.max(0, Math.min(1, o.p[i] + (float) q.nextGaussian() * .025f));
        return o;
    }

    public static void main(String[] z) {
        System.setProperty("java.awt.headless", "true");
        System.out.println("Riconoscimento su 80 disegni simulati");
        int n = 80; float[][] D = new float[n][]; Img[] I = new Img[n]; Circle[] C = new Circle[n];
        for (int i = 0; i < n; i++) { I[i] = ref(i + 1); C[i] = CoinFinder.find(I[i], null); D[i] = Desc.of(I[i], C[i]); }
        double worst = 0; for (Circle c : C) worst = Math.max(worst, Math.max(Math.abs(c.r - 192), Math.hypot(c.x - 219.5, c.y - 219.5)));
        check(worst < 5, String.format("bordo trovato sui riferimenti, scarto massimo %.1f px su raggio 192", worst));
        double tight = 0;
        for (int i = 0; i < 20; i++) {
            Img t = new Img(384, 384); for (int y = 0; y < 384; y++) System.arraycopy(I[i].p, (y + 28) * 440 + 28, t.p, y * 384, 384);
            Circle c = CoinFinder.find(t.pad(23), null); tight = Math.max(tight, Math.max(Math.abs(c.r - 192), Math.hypot(c.x - 23 - 191.5, c.y - 23 - 191.5)));
        }
        check(tight < 5, String.format("bordo trovato anche con immagini ritagliate a filo, scarto massimo %.1f px", tight));
        Random q = new Random(5); int top1 = 0, top5 = 0, circ = 0, N = 60; double ang = 0; int angN = 0, blurry = 0, soft = 0; List<Double> offs = new ArrayList<>(); long ms = 0;
        for (int t = 0; t < N; t++) {
            int i = q.nextInt(n); double deg = q.nextDouble() * 360 - 180; Img p = photo(i + 1, deg, q, 0, 0);
            long t0 = System.nanoTime();
            Circle c = CoinFinder.find(p, new Circle(449.5f, 549.5f, 340, 0));
            if (Math.abs(c.r - lastR) < lastR * .04 && Math.hypot(c.x - lastX, c.y - lastY) < lastR * .04) circ++;
            float[] d = Desc.of(p, c); float[] s = new float[n]; float[] g = new float[n];
            Desc.Match[] all = Desc.matchAll(d, Arrays.asList(D)); for (int k = 0; k < n; k++) { s[k] = all[k].score; g[k] = all[k].deg; }
            if (Checks.sharpness(p, c) < Checks.BLUR) blurry++; if (Checks.sharpness(p.blur(8), c) < Checks.BLUR) soft++;
            ms += System.nanoTime() - t0;
            int better = 0; for (int k = 0; k < n; k++) if (s[k] > s[i]) better++;
            if (better == 0) { top1++; ang += Math.abs(Desc.norm((float) (g[i] - deg))); angN++; offs.add((double) Align.offset(p, c, I[i], C[i], g[i]).dist); }
            if (better < 5) top5++;
        }
        check(blurry == 0 && soft >= N * .9, "avviso di foto sfocata: " + blurry + " falsi allarmi su " + N + ", sfocate riconosciute " + soft);
        check(circ >= N * .95, "bordo trovato sulle foto simulate: " + circ + "/" + N);
        check(top1 >= N * .9, "disegno giusto al primo posto: " + top1 + "/" + N + ", tra i primi cinque: " + top5 + "/" + N);
        check(ang / angN < 2, String.format("errore medio sull'angolo %.2f gradi; %.0f ms a foto con %d disegni", ang / angN, ms / 1e6 / N, n));
        Collections.sort(offs); double p95 = offs.get((int) (offs.size() * .95) - 1);
        int hit = 0, tot = 24; double sum = 0;
        for (int t = 0; t < tot; t++) {
            int i = q.nextInt(n); double a = q.nextDouble() * 6.28, deg = q.nextDouble() * 360; Img p = photo(i + 1, deg, q, .09 * Math.cos(a), .09 * Math.sin(a));
            Circle c = CoinFinder.find(p, new Circle(449.5f, 549.5f, 340, 0)); Desc.Match m = Desc.match(Desc.of(p, c), D[i]); Align.Offset o = Align.offset(p, c, I[i], C[i], m.deg);
            sum += o.dist; if (o.dist > .055) hit++;
        }
        check(p95 < .045, String.format("monete centrate: scarto misurato, 95%% sotto %.3f del raggio", p95));
        check(hit >= tot * .8, String.format("monete decentrate del 9%%: segnalate %d/%d, misura media %.3f", hit, tot, sum / tot));

        System.out.println("Allineamento dei due lati");
        check(Math.abs(Checks.axis(30, -30, true)) < .01 && Math.abs(Checks.axis(30, 150, false)) < .01, "moneta regolare: 0 gradi (euro e lire)");
        check(Math.abs(Checks.axis(10, 80, true) - 90) < .01 && Math.abs(Checks.axis(0, 0, false)) > 179, "asse ruotato riconosciuto");

        System.out.println("Lettura dell'anno");
        List<YearReader.Guess> y = YearReader.rank(Arrays.asList("REPVBBLICA", "L.100\n1974 R"), 1955, 1989); check(y.get(0).year == 1974 && y.get(0).sure, "1974 letto direttamente");
        y = YearReader.rank(Arrays.asList("I978", "l97B"), 1977, 2001); check(y.get(0).year == 1978, "1978 con caratteri confusi");
        y = YearReader.rank(Arrays.asList("2 EURO", "1957"), 2002, 2026); check(y.isEmpty() || !y.get(0).sure, "un anno impossibile viene scartato");
        y = YearReader.rank(Arrays.asList("REPVBBLICA ITALIANA"), 1955, 1989); check(y.isEmpty(), "nessun anno inventato senza cifre");

        TextHints h = new TextHints(Arrays.asList("REPVBBLICA ITALIANA", "L.100 1974"), 2026);
        check(h.year() == 1974 && h.bonus("ITL", "100l", 1955, 1989) > 1.5f && h.bonus("ITL", "100l", 1990, 1992) < h.bonus("ITL", "100l", 1955, 1989) && h.bonus("EUR", "2e", 2002, 2026) < 0, "testo: valuta, valore e anno orientano la classifica");
        check(new TextHints(Arrays.asList("50 EURO CENT"), 2026).bonus("EUR", "50c", 2002, 2026) > new TextHints(Arrays.asList("50 EURO CENT"), 2026).bonus("EUR", "2e", 2002, 2026), "50 EURO CENT non diventa 2 euro");
        check(new TextHints(new ArrayList<>(), 2026).bonus("EUR", "2e", 2002, 2026) == 0, "senza testo nessun effetto");
        System.out.println("Fonti");
        String base = "https://www.ecb.europa.eu/euro/coins/comm/html/comm_2024.it.html";
        String html = "<h1>Monete commemorative</h1><img src='/logo.png'><picture><img alt='x' src=\"comm_2024/Lithuania.jpg\"></picture><h3>Lituania</h3><p><strong>Effigie:</strong> giardini di paglia</p><p><strong>Tiratura:</strong> 500.000 pezzi</p>"
            + "<img src='comm_2024/San Marino1.jpg'/><h3>Repubblica di San Marino</h3><p><b>Effigie:</b> Ghirlandaio</p><img src='comm_2024/placeholder_coming_soon.jpg'><h3>Citt&#224; del Vaticano</h3><p><b>Effigie</b>: Marconi</p>";
        List<Sources.Comm> cm = Sources.comm(html, base, 2024);
        check(cm.size() == 3 && cm.get(0).country.equals("LT") && cm.get(0).title.equals("Giardini di paglia") && cm.get(0).url.endsWith("/comm/html/comm_2024/Lithuania.jpg"), "pagina BCE: foto, paese ed effigie abbinati");
        check(cm.get(1).url.endsWith("San%20Marino1.jpg") && cm.get(2).country.equals("VA") && cm.get(2).url == null, "spazi nei nomi e immagini segnaposto gestiti");
        cm = Sources.comm("<h3>Paesi dell'area dell'euro</h3><p><b>Effigie:</b> 10 anni</p><img src='comm_2009/joint_comm_2009_Austria.jpg'><img src='comm_2009/joint_comm_2009_Spain.jpg'>", base, 2009);
        check(cm.size() == 2 && cm.get(1).country.equals("ES") && cm.get(1).title.equals("10 anni"), "emissioni comuni divise per paese");
        String nat = "<h3>Belgium</h3><img src='/euro/coins/common/shared/img/be/Belgium_2euroAl.jpg'><img src='/euro/coins/common/shared/img/be/Belgium_2euro_2008.jpg'><img src='/euro/coins/common/shared/img/be/Belgium_2euro_2014ph.jpg'><img src='/euro/coins/common/shared/img/va/Vaticano_2euro_2016.jpg'>";
        List<Sources.Pic> pc = Sources.national(nat, "https://www.ecb.europa.eu/euro/coins/2euro/html/index.en.html");
        check(pc.size() == 4 && pc.get(0).country.equals("BE") && pc.get(3).country.equals("VA"), "lati nazionali per paese");
        check(Arrays.equals(Sources.series(Arrays.asList("a_2008.jpg"), new int[]{1999, 2008, 2014}, new int[]{2007, 2013, 2099}), new int[]{1}), "serie scelta dall'anno nel nome");
        String[][] f = {{"200 Lire Italiane - 1995.jpg", "1995", "200l 1995 X"}, {"IT-1960-Lire-100.jpg", "1960", "100l 1960 X"}, {"500 lire, 1960, Italy.jpg", "1960", "500l 1960 X"}, {"100 lire minerva small.jpg", "1991", "100l 1991 X"},
            {"50 Lire italiane - Terza Serie - 1991 99.png", "1991", "50l 1991 X"}, {"Italia 100 lire (o).jpg", "1993", "100l 1993 O"}, {"Coins of the Italian Republic (500 Lire) silver (Caravels).png", "0", "500l 0 X"}};
        for (String[] s : f) { Sources.Guess g = Sources.commons("File:" + s[0], "ITL", Integer.parseInt(s[1]), null); check(g != null && s[2].equals(g.den + " " + g.year + " " + g.side), s[0] + " -> " + (g == null ? null : g.den + " " + g.year + " " + g.side + " " + g.words)); }
        check(Sources.commons("File:IT-1991-serie-dritto.jpg", "ITL", 1991, null) == null, "foto di serie intere saltate");
        Sources.Guess g = Sources.commons("File:1 CHF 1903.jpg", "CHF", 0, null); check(g.den.equals("1f") && g.year == 1903, "1 CHF 1903");
        System.out.println(fail == 0 ? "TUTTO OK" : fail + " prove fallite"); System.exit(fail == 0 ? 0 : 1);
    }
}
