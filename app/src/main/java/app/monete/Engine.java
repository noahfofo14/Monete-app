package app.monete;

import ai.onnxruntime.*;
import android.graphics.*;
import app.monete.core.*;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.File;
import java.nio.FloatBuffer;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.json.*;

/** Dal paio di foto alla classifica di monete. */
final class Engine {
    private static final int IN = 224, TURNS = 12;
    private final Refs refs;
    private final Store st;
    private OrtSession ses;
    private TextRecognizer ocr;

    Engine(Refs r, Store s) { refs = r; st = s; }

    private synchronized OrtSession session() {
        File f = st.f("model.onnx");
        if (ses == null && f.exists()) try {
            OrtSession.SessionOptions o = new OrtSession.SessionOptions();
            o.setIntraOpNumThreads(4);
            ses = OrtEnvironment.getEnvironment().createSession(f.getAbsolutePath(), o);
        } catch (OrtException e) { f.delete(); }
        return ses;
    }
    boolean ready() { return session() != null; }

    /** Descrizione visiva dell'immagine; null se il modello non c'e'. */
    float[] embed(Bitmap b) throws OrtException {
        OrtSession s = session();
        if (s == null) return null;
        Bitmap q = b.getWidth() == IN ? b : Bitmap.createScaledBitmap(b, IN, IN, true);
        int[] px = new int[IN * IN];
        q.getPixels(px, 0, IN, 0, 0, IN, IN);
        FloatBuffer f = FloatBuffer.allocate(3 * IN * IN);
        float[] mean = {.485f, .456f, .406f}, sd = {.229f, .224f, .225f};
        for (int c = 0; c < 3; c++) for (int p : px) f.put((((p >> (16 - 8 * c)) & 255) / 255f - mean[c]) / sd[c]);
        f.rewind();
        try (OnnxTensor t = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), f, new long[]{1, 3, IN, IN});
             OrtSession.Result r = s.run(Collections.singletonMap(s.getInputNames().iterator().next(), t))) {
            float[][] h = ((float[][][]) r.get(0).getValue())[0];
            int d = h[0].length;
            float[] o = new float[2 * d];
            for (int i = 0; i < d; i++) { o[i] = h[0][i]; float m = 0; for (int k = 1; k < h.length; k++) m += h[k][i]; o[d + i] = m / (h.length - 1); }
            unit(o, 0, d); unit(o, d, d);
            return o;
        }
    }
    private static void unit(float[] v, int a, int n) { double s = 0; for (int i = a; i < a + n; i++) s += v[i] * v[i]; float k = (float) (Math.sqrt(.5 / Math.max(1e-12, s))); for (int i = a; i < a + n; i++) v[i] *= k; }

    private List<String> read(Bitmap b) {
        if (ocr == null) ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        List<String> o = new ArrayList<>();
        try {
            Text t = Tasks.await(ocr.process(InputImage.fromBitmap(b, 0)), 8, TimeUnit.SECONDS);
            for (Text.TextBlock k : t.getTextBlocks()) for (Text.Line l : k.getLines()) o.add(l.getText());
        } catch (Exception ignored) { }
        return o;
    }

    private static final class Side { Bitmap bmp; Img img; Circle c; float[] z, deg; String file; }

    private Side side(String path, boolean guide, List<Refs.Ref> rs, List<String> warn, String name) throws Exception {
        Side s = new Side();
        s.bmp = Bmp.load(Store.bytes(new File(path)), 1600);
        if (s.bmp == null) throw new Exception("Non riesco ad aprire la foto.");
        s.img = Bmp.gray(s.bmp);
        Circle prior = guide ? new Circle(s.img.w / 2f, s.img.h / 2f, s.img.w / 2f / CameraActivity.MARGIN, 0) : null;
        s.c = CoinFinder.find(s.img, prior);
        if (s.c.score < .22f) warn.add("Non vedo bene il bordo del " + name + ": usa uno sfondo scuro e uniforme.");
        if (Checks.sharpness(s.img, s.c) < Checks.BLUR) warn.add("Il " + name + " sembra sfocato.");
        if (Checks.glare(s.img, s.c) > .06f) warn.add("C'è un riflesso sul " + name + ".");
        float[] d = Desc.of(s.img, s.c), p = new float[rs.size()], v = new float[rs.size()];
        s.deg = new float[rs.size()];
        List<float[]> all = new ArrayList<>();
        for (Refs.Ref r : rs) all.add(r.desc);
        Desc.Match[] ms = Desc.matchAll(d, all);
        for (int i = 0; i < p.length; i++) { p[i] = ms[i].score; s.deg[i] = ms[i].deg; }
        s.z = Fusion.z(p);
        if (ready()) {
            Arrays.fill(v, -1);
            for (int t = 0; t < TURNS; t++) {
                float[] e = embed(Bmp.crop(s.bmp, s.c, IN, IN * .47f, t * 360f / TURNS));
                for (int i = 0; i < v.length; i++) { float[] r = rs.get(i).emb; if (r == null) continue; float x = 0; for (int k = 0; k < r.length; k++) x += r[k] * e[k]; if (x > v[i]) v[i] = x; }
            }
            float[] w = Fusion.z(v);
            for (int i = 0; i < w.length; i++) s.z[i] = .5f * s.z[i] + .5f * w[i];
        }
        s.file = "photos/" + Long.toString(System.nanoTime(), 36) + name.charAt(0) + ".jpg";
        return s;
    }

    JSONObject recognize(JSONObject a) throws Exception {
        List<Refs.Ref> rs = refs.snapshot();
        if (rs.isEmpty()) throw new Exception("Prima scarica le immagini di riferimento.");
        boolean guide = a.optBoolean("guided");
        List<String> warn = new ArrayList<>();
        Side A = side(a.getString("front"), guide, rs, warn, "fronte"), B = a.isNull("back") || !a.has("back") ? null : side(a.getString("back"), guide, rs, warn, "retro");

        // riferimenti di ogni tipo
        Map<String, List<Integer>[]> m = new LinkedHashMap<>();
        for (int i = 0; i < rs.size(); i++) {
            Refs.Ref r = rs.get(i);
            if (r.common == null) for (String t : r.types) if (refs.types.containsKey(t)) slot(m, t)[r.side == 'O' ? 0 : r.side == 'R' ? 1 : 2].add(i);
        }
        for (String id : new ArrayList<>(m.keySet())) {
            JSONObject t = refs.types.get(id);
            if (t.optString("a").equals("EUR")) for (int i = 0; i < rs.size(); i++) if (t.optString("d").equals(rs.get(i).common)) slot(m, id)[1].add(i);
        }
        List<Fusion.Type> ty = new ArrayList<>();
        for (Map.Entry<String, List<Integer>[]> e : m.entrySet()) ty.add(new Fusion.Type(e.getKey(), arr(e.getValue()[0]), arr(e.getValue()[1]), arr(e.getValue()[2])));

        // prima classifica, poi il testo letto con la moneta raddrizzata
        List<Fusion.Cand> c = Fusion.rank(ty, A.z, B == null ? null : B.z, null);
        if (c.isEmpty()) throw new Exception("Prima scarica le immagini di riferimento.");
        List<String> tx = new ArrayList<>();
        Fusion.Cand top = c.get(0);
        tx.addAll(texts(A, top.refA)); if (B != null) tx.addAll(texts(B, top.refB));
        int now = Calendar.getInstance().get(Calendar.YEAR);
        TextHints h = new TextHints(tx, now);
        float[] bonus = new float[ty.size()];
        for (int i = 0; i < bonus.length; i++) { JSONObject t = refs.types.get(ty.get(i).id); bonus[i] = h.bonus(t.optString("a"), t.optString("d"), t.getInt("from"), t.isNull("to") ? now : t.getInt("to")); }
        c = Fusion.rank(ty, A.z, B == null ? null : B.z, bonus);

        int conf = Fusion.confidence(c);
        JSONArray out = new JSONArray();
        for (int k = 0; k < Math.min(6, c.size()); k++) out.put(cand(c.get(k), k, k == 0 ? conf : Math.min(conf, 1), A, B, rs, tx, now));
        JSONObject r = new JSONObject().put("cand", out).put("warn", new JSONArray(warn)).put("f", A.file);
        Bmp.save(Bmp.crop(A.bmp, A.c, Bmp.PHOTO, Bmp.PHOTO_R, top.refA >= 0 ? A.deg[top.refA] : 0), st.f(A.file), 88);
        if (B != null) { Bmp.save(Bmp.crop(B.bmp, B.c, Bmp.PHOTO, Bmp.PHOTO_R, top.refB >= 0 ? B.deg[top.refB] : 0), st.f(B.file), 88); r.put("b", B.file); }
        return r;
    }

    private List<String> texts(Side s, int ref) {
        float d = ref >= 0 ? s.deg[ref] : 0;
        List<String> o = new ArrayList<>(read(Bmp.crop(s.bmp, s.c, 900, 440, d)));
        // alcune date sono in verticale o lungo il bordo
        for (float t : new float[]{90, 180, 270}) o.addAll(read(Bmp.crop(s.bmp, s.c, 900, 440, d + t)));
        return o;
    }

    private JSONObject cand(Fusion.Cand c, int rank, int conf, Side A, Side B, List<Refs.Ref> rs, List<String> tx, int now) throws Exception {
        JSONObject t = refs.types.get(c.type.id), o = new JSONObject().put("id", c.type.id).put("conf", conf).put("swap", c.swapped);
        JSONArray ys = new JSONArray();
        for (YearReader.Guess g : YearReader.rank(tx, t.getInt("from"), t.isNull("to") ? now : t.getInt("to"))) { if (ys.length() == 5) break; ys.put(new JSONObject().put("y", g.year).put("sure", g.sure)); }
        o.put("years", ys);
        Side so = c.swapped ? B : A, sr = c.swapped ? A : B;
        int ro = c.swapped ? c.refB : c.refA, rr = c.swapped ? c.refA : c.refB;
        if (so == null) { so = A; ro = c.refA; }
        measure(o, "O", so, ro, rs, rank); measure(o, "R", sr, rr, rs, rank);
        if (t.optString("a").equals("EUR") && sr != null) {
            int b = -1, e = -1;
            for (int i = 0; i < rs.size(); i++) if (rs.get(i).common != null) { if (b < 0 || sr.z[i] > sr.z[b]) b = i; if (rs.get(i).common.equals(t.optString("d")) && (e < 0 || sr.z[i] > sr.z[e])) e = i; }
            if (b >= 0 && e >= 0 && b != e && !rs.get(b).common.equals(t.optString("d")) && sr.z[b] - sr.z[e] > 1.2f) o.put("backDen", rs.get(b).common);
            // vecchia o nuova mappa: solo se ho entrambe e la differenza e' netta
            float vo = -99, vn = -99;
            for (int i = 0; i < rs.size(); i++) if (t.optString("d").equals(rs.get(i).common)) { if (rs.get(i).old) vo = Math.max(vo, sr.z[i]); else vn = Math.max(vn, sr.z[i]); }
            if (vo > -90 && vn > -90 && Math.abs(vo - vn) > .6f) o.put("map", vo > vn ? "old" : "new");
        }
        return o;
    }

    private void measure(JSONObject o, String k, Side s, int ref, List<Refs.Ref> rs, int rank) throws Exception {
        if (s == null || ref < 0) return;
        Refs.Ref r = rs.get(ref);
        o.put("deg" + k, s.deg[ref]);
        File f = refs.img(r.key);
        if (rank > 2 || !f.exists()) return;
        Bitmap rb = Bmp.load(Store.bytes(f), Bmp.REF);
        Align.Offset a = Align.offset(s.img, s.c, Bmp.gray(rb), new Circle(Bmp.REF / 2f - .5f, Bmp.REF / 2f - .5f, Bmp.REF_R, 1), s.deg[ref]);
        if (a.score > .3f) o.put("off" + k, a.dist);
        String w = "work/" + rank + k + System.nanoTime() + ".jpg";
        Bmp.save(Bmp.crop(s.bmp, s.c, Bmp.REF * 2, Bmp.REF_R * 2, s.deg[ref]), st.f(w), 85);
        o.put("cmp" + k, new JSONArray().put(w).put("refs/" + r.key + ".jpg"));
    }

    /** Solo ritaglio, per le monete inserite a mano. */
    JSONObject prepare(JSONObject a) throws Exception {
        JSONObject o = new JSONObject();
        for (String[] k : new String[][]{{"front", "f"}, {"back", "b"}}) if (a.has(k[0]) && !a.isNull(k[0])) {
            Bitmap b = Bmp.load(Store.bytes(new File(a.getString(k[0]))), 1600);
            Img g = Bmp.gray(b);
            Circle c = CoinFinder.find(g, a.optBoolean("guided") ? new Circle(g.w / 2f, g.h / 2f, g.w / 2f / CameraActivity.MARGIN, 0) : null);
            String f = "photos/" + Long.toString(System.nanoTime(), 36) + k[1] + ".jpg";
            Bmp.save(Bmp.crop(b, c, Bmp.PHOTO, Bmp.PHOTO_R, 0), st.f(f), 88);
            o.put(k[1], f);
        }
        return o;
    }

    /** Impara dalle foto confermate: diventano riferimenti in piu' per quel tipo. */
    void learn(JSONObject a) throws Exception {
        boolean known = !a.isNull("degO") || !a.isNull("degR"), swap = a.optBoolean("swap");
        String[][] l = {{"f", swap ? "R" : "O"}, {"b", swap ? "O" : "R"}};
        for (String[] x : l) {
            if (a.isNull(x[0]) || !a.has(x[0])) continue;
            if (x[1].equals("R") && refs.types.get(a.getString("t")).optString("a").equals("EUR")) continue;
            Bitmap b = Bmp.load(Store.bytes(st.f(a.getString(x[0]))), Bmp.PHOTO);
            Refs.Ref r = make(b, new Circle(Bmp.PHOTO / 2f - .5f, Bmp.PHOTO / 2f - .5f, Bmp.PHOTO_R, 1), "u-" + a.getString("id") + x[1], known ? x[1].charAt(0) : 'X');
            r.types.add(a.getString("t")); r.credit = "";
            refs.add(r);
        }
        refs.save();
    }

    Refs.Ref make(Bitmap b, Circle c, String key, char side) throws Exception {
        Refs.Ref r = new Refs.Ref();
        r.key = key; r.side = side;
        r.desc = Desc.of(Bmp.gray(b), c);
        r.emb = embed(Bmp.crop(b, c, IN, IN * .47f, 0));
        Bmp.save(Bmp.crop(b, c, Bmp.REF, Bmp.REF_R, 0), refs.img(key), 86);
        return r;
    }

    @SuppressWarnings("unchecked")
    private static List<Integer>[] slot(Map<String, List<Integer>[]> m, String k) { return m.computeIfAbsent(k, x -> new List[]{new ArrayList<Integer>(), new ArrayList<Integer>(), new ArrayList<Integer>()}); }
    private static int[] arr(List<Integer> l) { int[] o = new int[l.size()]; for (int i = 0; i < o.length; i++) o[i] = l.get(i); return o; }
}
