package app.monete;

import android.graphics.Bitmap;
import app.monete.core.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Prima preparazione: scarica modello e immagini dalle fonti e ne calcola le impronte. Riprende da dove si era fermata. */
final class Setup {
    interface Progress { void at(JSONObject s); }
    private static final String ECB = "https://www.ecb.europa.eu/euro/coins/", WIKI = "https://commons.wikimedia.org/w/api.php?format=json&formatversion=2&action=query&",
        MINT = "https://prod-swissmintch-hcms-sdweb.imgix.net/dam/en/sd-web/";
    // la variante "quantized" usa pesi senza segno, gli unici che il motore accetta di sicuro su tutti i telefoni
    private static final String[] MODEL = {"https://huggingface.co/Xenova/dinov2-small/resolve/main/onnx/model_quantized.onnx", "https://huggingface.co/onnx-community/dinov2-small/resolve/main/onnx/model_quantized.onnx"};
    private static final String[][] CHF = {
        {"-YAWW6PnOV1R/5-rappen-425x120px.jpg", "chf-5r-2,chf-5r-3"}, {"MNrG50YvlEqx/10-rappen-425x133px.jpg", "chf-10r-2"}, {"ajyuxXZFiIPx/20-rappen-425x146px.jpg", "chf-20r-2,chf-20r-3"},
        {"AJKJXBRa5txQ/50-rappen-425x126px.jpg", "chf-50r-2,chf-50r-3,chf-50r-4"}, {"m75OXjGbYcNK/1-franken-425x159px.jpg", "chf-1f-2,chf-1f-3,chf-1f-4"},
        {"N4k8NgrgDR48/2-franken-425x186px.jpg", "chf-2f-2,chf-2f-3,chf-2f-4"}, {"Z6811vWPIblY/5-franken-425x213px.jpg", "chf-5f-3,chf-5f-4,chf-5f-5"}};

    private static final class Job { String url, key, credit, common; boolean old, pair; char side; List<String> types = new ArrayList<>(); }
    private final Refs refs; private final Store st; private final Engine eng; private final Progress pr;
    private final Set<String> failed = new LinkedHashSet<>();
    private final List<Job> jobs = new ArrayList<>();
    private int net;

    Setup(Refs r, Store s, Engine e, Progress p) { refs = r; st = s; eng = e; pr = p; }

    static JSONObject status(Refs r, Store st) throws JSONException {
        JSONObject o = new JSONObject(st.text("setup.json", "{\"state\":\"no\"}"));
        int n = r.snapshot().size();
        if (o.optString("state").equals("no") && n > 0) o.put("state", "part");
        return o.put("refs", n);
    }

    private void say(String step, int n, int tot) throws JSONException { pr.at(new JSONObject().put("state", "run").put("step", step).put("n", n).put("tot", tot)); }

    byte[] get(String url) throws IOException {
        IOException last = null;
        for (int i = 0; i < 4; i++) {
            HttpURLConnection c = null;
            try {
                URL u = new URL(url);
                for (int hop = 0; hop < 6; hop++) {
                    c = (HttpURLConnection) u.openConnection();
                    c.setConnectTimeout(20000); c.setReadTimeout(40000); c.setInstanceFollowRedirects(false);
                    c.setRequestProperty("User-Agent", "MoneteApp/1.0 (https://github.com/noahfofo14/Monete-app)");
                    int k = c.getResponseCode();
                    if (k >= 300 && k < 400 && c.getHeaderField("Location") != null) { u = new URL(u, c.getHeaderField("Location")); if (!u.getProtocol().equals("https")) throw new IOException("Collegamento non sicuro"); c.disconnect(); continue; }
                    if (k == 404 || k == 403 || k == 410) throw new FileNotFoundException("" + k);
                    if (k != 200) throw new IOException("Risposta " + k);
                    try (InputStream in = c.getInputStream()) { byte[] r = Store.all(in); net = 0; return r; }
                }
                throw new IOException("Troppi rinvii");
            } catch (FileNotFoundException e) { throw e; }
            catch (IOException e) { last = e; try { Thread.sleep(1500L * (i + 1)); } catch (InterruptedException x) { throw new IOException(x); } }
            finally { if (c != null) c.disconnect(); }
        }
        if (++net >= 3) throw new NoNet();
        throw last;
    }
    static final class NoNet extends IOException { NoNet() { super("La connessione non risponde. Controlla il Wi-Fi e premi Riprendi."); } }
    private String page(String url) throws IOException { return new String(get(url), StandardCharsets.UTF_8); }

    void run() throws Exception {
        model();
        ecb();
        for (String[] c : CHF) { Job j = new Job(); j.url = MINT + c[0]; j.key = "mint-" + c[1].split(",")[0]; j.credit = "Swissmint"; j.pair = true; j.types.addAll(Arrays.asList(c[1].split(","))); jobs.add(j); }
        try { commons(); } catch (NoNet e) { throw e; } catch (IOException | JSONException e) { failed.add("Wikimedia Commons"); }
        int n = 0, bad = 0;
        for (Job j : jobs) {
            say("Immagini delle monete", n++, jobs.size());
            if (refs.has(j.key) || refs.has(j.key + "-O")) continue;
            try { image(j); } catch (NoNet e) { refs.save(); throw e; } catch (Exception e) { bad++; }
            if (n % 25 == 0) refs.save();
            Thread.sleep(60);
        }
        refs.save();
        if (bad > 0) failed.add(bad + (bad == 1 ? " immagine" : " immagini"));
        if (refs.snapshot().isEmpty()) throw new IOException("Nessuna immagine scaricata. Riprova più tardi.");
        st.write("setup.json", new JSONObject().put("state", "ok").put("failed", new JSONArray(failed)).toString());
    }

    private void model() throws Exception {
        if (eng.ready()) return;
        say("Modello di riconoscimento (24 MB)", 0, 1);
        for (String u : MODEL) try {
            byte[] b = get(u);
            if (b.length < 5_000_000) continue;
            File t = st.f("model.tmp");
            Files.write(t.toPath(), b);
            Files.move(t.toPath(), st.f("model.onnx").toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (eng.ready()) return;
        } catch (NoNet e) { throw e; } catch (IOException ignored) { }
        failed.add("modello di riconoscimento");
    }

    private void ecb() throws Exception {
        int now = Calendar.getInstance().get(Calendar.YEAR), i = 0;
        JSONArray all = new JSONArray();
        Map<String, JSONObject> old = new LinkedHashMap<>();
        JSONArray prev = new JSONArray(st.text("comm.json", "[]"));
        for (int k = 0; k < prev.length(); k++) old.put(prev.getJSONObject(k).getString("id"), prev.getJSONObject(k));
        for (int y = 2004; y <= now; y++) {
            say("Elenco delle commemorative", i++, now - 2003);
            String u = ECB + "comm/html/comm_" + y + ".it.html";
            try {
                List<Sources.Comm> l = Sources.comm(page(u), u, y);
                if (l.isEmpty() && y < now) failed.add("commemorative " + y);
                for (Sources.Comm c : l) {
                    old.put(c.id, new JSONObject().put("id", c.id).put("c", c.country).put("y", y).put("n", c.title).put("desc", c.desc.length() > 600 ? c.desc.substring(0, 600) : c.desc).put("tir", c.mintage));
                    if (c.url != null) { Job j = new Job(); j.url = c.url; j.key = c.id; j.credit = "Banca centrale europea"; j.side = 'O'; j.types.add(c.id); jobs.add(j); }
                }
            } catch (NoNet e) { throw e; } catch (IOException e) { if (y < now) failed.add("commemorative " + y); }
        }
        for (JSONObject o : old.values()) all.put(o);
        st.write("comm.json", all.toString());
        refs.loadComm();

        String[][] d = {{"1cent", "1c"}, {"2cents", "2c"}, {"5cents", "5c"}, {"10cents", "10c"}, {"20cents", "20c"}, {"50cents", "50c"}, {"1euro", "1e"}, {"2euro", "2e"}};
        for (int k = 0; k < d.length; k++) {
            say("Lati nazionali", k, d.length);
            String u = ECB + d[k][0] + "/html/index.en.html";
            try {
                Map<String, List<Sources.Pic>> by = new LinkedHashMap<>();
                for (Sources.Pic p : Sources.national(page(u), u)) by.computeIfAbsent(p.country, x -> new ArrayList<>()).add(p);
                for (Map.Entry<String, List<Sources.Pic>> e : by.entrySet()) {
                    List<JSONObject> s = new ArrayList<>();
                    for (JSONObject t : refs.types.values()) if (t.optString("a").equals("EUR") && t.optString("c").equals(e.getKey()) && t.optString("d").equals(d[k][1]) && !t.has("com")) s.add(t);
                    int[] f = new int[s.size()], g = new int[s.size()];
                    for (int q = 0; q < f.length; q++) { f[q] = s.get(q).getInt("from"); g[q] = s.get(q).isNull("to") ? now : s.get(q).getInt("to"); }
                    List<String> fn = new ArrayList<>();
                    for (Sources.Pic p : e.getValue()) fn.add(p.file);
                    int[] m = Sources.series(fn, f, g);
                    for (int q = 0; q < m.length; q++) if (m[q] >= 0) { Job j = new Job(); j.url = e.getValue().get(q).url; j.key = "ecb-" + s.get(m[q]).getString("id") + "-" + q; j.credit = "Banca centrale europea"; j.side = 'O'; j.types.add(s.get(m[q]).getString("id")); jobs.add(j); }
                }
                if (by.size() < 15) failed.add("lati nazionali " + d[k][0]);
            } catch (NoNet e) { throw e; } catch (IOException e) { failed.add("lati nazionali " + d[k][0]); }
        }
        String u = ECB + "common/html/index.en.html";
        try {
            List<Sources.Common> l = Sources.common(page(u), u);
            for (Sources.Common c : l) { Job j = new Job(); j.url = c.url; j.common = c.den; j.old = c.old; j.side = 'R'; j.key = "eu-" + c.den + (c.old ? "-old" : "") + "-" + Integer.toHexString(c.url.hashCode()); j.credit = "Banca centrale europea"; jobs.add(j); }
            if (l.isEmpty()) failed.add("lato comune");
        } catch (NoNet e) { throw e; } catch (IOException e) { failed.add("lato comune"); }
    }

    private List<String[]> members(String cat, String type) throws Exception {
        List<String[]> o = new ArrayList<>();
        JSONObject j = new JSONObject(page(WIKI + "list=categorymembers&cmlimit=500&cmtype=" + type + "&cmtitle=" + URLEncoder.encode(cat, "UTF-8")));
        JSONArray a = j.getJSONObject("query").getJSONArray("categorymembers");
        for (int i = 0; i < a.length(); i++) o.add(new String[]{a.getJSONObject(i).getString("title"), cat});
        return o;
    }

    private void commons() throws Exception {
        Map<String, Sources.Guess> pick = new LinkedHashMap<>();
        for (int y = 1946; y <= 2001; y++) {
            say("Elenco delle lire", y - 1946, 56);
            for (String[] f : members("Category:Coins of the Italian Republic (" + y + ")", "file")) { Sources.Guess g = Sources.commons(f[0], "ITL", y, null); if (g != null) pick.putIfAbsent(f[0], g); }
        }
        List<String[]> cats = members("Category:Swiss Franc coins", "subcat");
        cats.add(new String[]{"Category:Swiss Franc coins", ""});
        for (int i = 0; i < cats.size(); i++) {
            say("Elenco dei franchi", i, cats.size());
            Matcher m = Pattern.compile("(?i)category:(1/2|\\d+) (swiss francs?|rappen|centimes?)").matcher(cats.get(i)[0]);
            String den = m.find() ? (m.group(1).equals("1/2") ? "50r" : m.group(1) + (m.group(2).toLowerCase(Locale.ROOT).startsWith("s") ? "f" : "r")) : null;
            for (String[] f : members(cats.get(i)[0], "file")) { Sources.Guess g = Sources.commons(f[0], "CHF", 0, den); if (g != null) pick.putIfAbsent(f[0], g); }
        }
        Map<String, Integer> count = new HashMap<>();
        Map<String, String> chosen = new LinkedHashMap<>();
        for (Map.Entry<String, Sources.Guess> e : pick.entrySet()) {
            String t = typeOf(e.getValue());
            if (t != null && count.merge(t, 1, Integer::sum) <= 4) chosen.put(e.getKey(), t);
        }
        List<String> titles = new ArrayList<>(chosen.keySet());
        for (int i = 0; i < titles.size(); i += 40) {
            say("Licenze delle immagini", i, titles.size());
            String q = URLEncoder.encode(String.join("|", titles.subList(i, Math.min(titles.size(), i + 40))), "UTF-8");
            JSONArray p = new JSONObject(page(WIKI + "prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=960&iiextmetadatafilter=Artist%7CLicenseShortName&titles=" + q)).getJSONObject("query").getJSONArray("pages");
            for (int k = 0; k < p.length(); k++) {
                JSONObject o = p.getJSONObject(k);
                String title = o.getString("title"), t = chosen.get(title);
                JSONArray ii = o.optJSONArray("imageinfo");
                if (t == null || ii == null) continue;
                JSONObject in = ii.getJSONObject(0), em = in.optJSONObject("extmetadata");
                Job j = new Job();
                j.url = in.optString("thumburl", in.optString("url")); j.key = "wm-" + Integer.toHexString(title.hashCode()); j.side = pick.get(title).side; j.pair = true; j.types.add(t);
                j.credit = title.replaceFirst("^File:", "") + " · " + meta(em, "Artist") + " · " + meta(em, "LicenseShortName") + " · Wikimedia Commons";
                jobs.add(j);
            }
        }
    }
    private static String meta(JSONObject em, String k) {
        String s = em == null || em.optJSONObject(k) == null ? "" : em.optJSONObject(k).optString("value").replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? "autore non indicato" : s.length() > 60 ? s.substring(0, 60) : s;
    }

    /** Un'immagine entra solo se indica un tipo senza ambiguita'. */
    private String typeOf(Sources.Guess g) throws JSONException {
        List<String> base = new ArrayList<>(), named = new ArrayList<>();
        for (JSONObject t : refs.types.values()) {
            if (!t.optString("a").equals(g.area)) continue;
            String d = t.optString("d");
            if (!d.equals(g.den) && !d.equals(g.den + "o")) continue;
            if (g.year != 0 && (g.year < t.getInt("from") || (!t.isNull("to") && g.year > t.getInt("to")))) continue;
            JSONArray kw = t.optJSONArray("kw");
            boolean hit = false;
            if (kw != null) for (int i = 0; i < kw.length(); i++) if (g.words.contains(kw.getString(i))) hit = true;
            if (hit) named.add(t.getString("id")); else if (!t.has("com") && kw == null) base.add(t.getString("id"));
        }
        if (named.size() == 1) return named.get(0);
        return named.isEmpty() && base.size() == 1 && g.words.isEmpty() ? base.get(0) : null;
    }

    private void image(Job j) throws Exception {
        Bitmap b = Bmp.load(get(j.url), 1000);
        if (b == null) throw new IOException("Immagine non valida");
        float ratio = (float) b.getWidth() / b.getHeight();
        if (j.pair && ratio > 1.5f && ratio < 4) {
            int w = b.getWidth() / 2;
            for (int k = 0; k < 2; k++) add(j, Bitmap.createBitmap(b, k * w, 0, w, b.getHeight()), j.key + (k == 0 ? "-O" : "-R"), k == 0 ? 'O' : 'R');
        } else if (ratio > .75f && ratio < 1.35f) add(j, b, j.key, j.side == 0 ? 'X' : j.side);
        else throw new IOException("Formato inatteso");
    }
    private void add(Job j, Bitmap b, String key, char side) throws Exception {
        // margine del 6%: molte immagini ufficiali sono ritagliate a filo
        Img g = Bmp.gray(b);
        int m = Math.max(b.getWidth(), b.getHeight()) * 6 / 100;
        Circle q = CoinFinder.find(g.pad(m), null), c = new Circle(q.x - m, q.y - m, q.r, q.score);
        if (c.score < .25f) throw new IOException("Moneta non trovata");
        Refs.Ref r = eng.make(b, c, key, side);
        r.types.addAll(j.types); r.credit = j.credit; r.common = j.common; r.old = j.old;
        refs.add(r);
    }
}
