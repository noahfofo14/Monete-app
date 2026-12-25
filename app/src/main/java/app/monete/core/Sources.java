package app.monete.core;

import java.net.URI;
import java.util.*;
import java.util.regex.*;

/** Legge le pagine della BCE e i nomi dei file di Wikimedia Commons. */
public final class Sources {
    public static final class Comm { public String country, url, title = "", desc = "", mintage = "", date = "", id; public int year; }
    public static final class Pic { public String country, url, file; }
    public static final class Common { public String den, url; public boolean old; }
    public static final class Guess { public String area, den; public int year; public char side = 'X'; public boolean pair; public Set<String> words = new LinkedHashSet<>(); }

    private static final Map<String, String> NAMES = new HashMap<>(), FOLDER = new HashMap<>();
    static {
        String[] n = {"andorra AD", "austria AT", "belgio BE", "belgium BE", "bulgaria BG", "cipro CY", "cyprus CY", "croazia HR", "croatia HR", "estonia EE", "finlandia FI", "finland FI",
            "francia FR", "france FR", "germania DE", "germany DE", "grecia GR", "greece GR", "irlanda IE", "ireland IE", "italia IT", "italy IT", "lettonia LV", "latvia LV",
            "lituania LT", "lithuania LT", "lussemburgo LU", "luxembourg LU", "malta MT", "monaco MC", "paesibassi NL", "netherlands NL", "thenetherlands NL", "portogallo PT", "portugal PT",
            "sanmarino SM", "slovacchia SK", "slovakia SK", "slovenia SI", "spagna ES", "spain ES", "vaticano VA", "vatican VA", "cittadelvaticano VA", "vaticancity VA"};
        for (String s : n) NAMES.put(s.split(" ")[0], s.split(" ")[1]);
        String[] f = {"at AT", "be BE", "bg BG", "hr HR", "cy CY", "et EE", "ee EE", "fi FI", "fr FR", "de DE", "gr GR", "el GR", "ie IE", "it IT", "lv LV", "lt LT", "lu LU", "mt MT",
            "mo MC", "mc MC", "nl NL", "pt PT", "sm SM", "sk SK", "sl SI", "si SI", "es ES", "va VA", "ad AD", "an AD"};
        for (String s : f) FOLDER.put(s.split(" ")[0], s.split(" ")[1]);
    }

    static String plain(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
    public static String country(String s) {
        String k = plain(s).replace("repubblica di ", "").replace("principato di ", "").replaceAll("[^a-z]", "");
        return NAMES.get(k);
    }

    static String text(String h) {
        h = h.replaceAll("(?s)<[^>]+>", " ").replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&rsquo;", "’").replace("&lt;", "<").replace("&gt;", ">");
        Matcher m = Pattern.compile("&#(\\d+);").matcher(h);
        StringBuffer b = new StringBuffer();
        while (m.find()) m.appendReplacement(b, Matcher.quoteReplacement(new String(Character.toChars(Integer.parseInt(m.group(1))))));
        return m.appendTail(b).toString().replaceAll("[\\s\\u00a0]+", " ").trim();
    }

    static String abs(String base, String src) {
        try { return URI.create(base).resolve(src.trim().replace(" ", "%20")).toString(); } catch (Exception e) { return null; }
    }

    private static String attr(String tag, String name) {
        Matcher m = Pattern.compile("\\s" + name + "\\s*=\\s*(\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE).matcher(tag);
        return m.find() ? (m.group(2) != null ? m.group(2) : m.group(3)) : null;
    }
    private static String src(String tag) { String s = attr(tag, "data-src"); return s != null ? s : attr(tag, "src"); }
    private static String fileOf(String url) { String f = url.substring(url.lastIndexOf('/') + 1); int q = f.indexOf('?'); return q < 0 ? f : f.substring(0, q); }
    private static boolean photo(String url) { return url != null && url.matches("(?i).*\\.(jpe?g|png|gif|webp)(\\?.*)?$") && !plain(url).contains("placeholder"); }

    private static final Pattern TOK = Pattern.compile("(?is)<img\\b[^>]*>|<h([1-5])\\b[^>]*>(.*?)</h\\1>|<p\\b[^>]*>(.*?)</p>|<li\\b[^>]*>(.*?)</li>");

    /** Commemorative di un anno. Nella pagina ogni foto precede il titolo con il paese. */
    public static List<Comm> comm(String html, String base, int year) {
        List<Comm> out = new ArrayList<>();
        List<String> pend = new ArrayList<>();
        Comm cur = null; List<Comm> joint = null;
        Matcher m = TOK.matcher(html);
        while (m.find()) {
            String t = m.group();
            if (t.regionMatches(true, 0, "<img", 0, 4)) {
                String s = src(t), u = s == null ? null : abs(base, s);
                if (u != null && plain(u).contains("comm")) pend.add(u);
            } else if (m.group(2) != null) {
                String c = country(text(m.group(2)));
                if (c != null) {
                    cur = new Comm(); cur.country = c; cur.year = year; joint = null;
                    cur.url = pend.isEmpty() ? null : pend.get(pend.size() - 1);
                    out.add(cur); pend.clear();
                } else { cur = null; joint = new ArrayList<>(); flush(pend, joint, out, year); }
            } else {
                String b = text(m.group(3) != null ? m.group(3) : m.group(4));
                if (joint != null) { flush(pend, joint, out, year); if (!joint.isEmpty()) for (Comm c : joint) field(c, b); else if (b.length() > 0) { Comm d = new Comm(); field(d, b); hold = merge(hold, d); } }
                else if (cur != null) field(cur, b);
            }
        }
        if (joint != null) flush(pend, joint, out, year);
        for (Comm c : out) {
            if (c.title.isEmpty() && hold != null && c.url != null && plain(c.url).contains("joint")) { c.title = hold.title; c.date = hold.date; }
            c.id = "c-" + year + "-" + c.country.toLowerCase(Locale.ROOT) + "-" + Integer.toHexString((c.url != null ? fileOf(c.url) : c.title).hashCode());
            if (!photo(c.url)) c.url = null;
        }
        hold = null;
        return out;
    }
    private static Comm hold;
    private static Comm merge(Comm a, Comm b) { if (a == null) return b; if (a.title.isEmpty()) a.title = b.title; if (a.date.isEmpty()) a.date = b.date; return a; }

    /** Emissioni comuni: tante foto sotto un solo titolo, il paese e' nel nome del file. */
    private static void flush(List<String> pend, List<Comm> joint, List<Comm> out, int year) {
        for (String u : new ArrayList<>(pend)) {
            String f = fileOf(u).replaceAll("(?i)%20|\\.[a-z]+$", ""), c = null;
            for (String w : f.split("[_\\-]")) { String k = country(w); if (k != null) c = k; }
            if (c == null || !plain(u).contains("joint")) continue;
            Comm x = new Comm(); x.country = c; x.year = year; x.url = u;
            joint.add(x); out.add(x); pend.remove(u);
        }
    }

    private static void field(Comm c, String s) {
        int i = s.indexOf(':');
        if (i < 0 || i > 40) return;
        String k = plain(s.substring(0, i)), v = s.substring(i + 1).trim();
        if (v.isEmpty()) return;
        if (k.startsWith("effigie") || k.startsWith("feature") || k.startsWith("oggetto") || k.startsWith("tema") || k.startsWith("soggetto")) { if (c.title.isEmpty()) c.title = Character.toUpperCase(v.charAt(0)) + v.substring(1); }
        else if (k.startsWith("descrizione") || k.startsWith("description")) { if (c.desc.isEmpty()) c.desc = v; }
        else if (k.startsWith("tiratura") || k.startsWith("volume") || k.startsWith("issuing volume")) { if (c.mintage.isEmpty()) c.mintage = v; }
        else if (k.startsWith("data") || k.startsWith("issuing date")) { if (c.date.isEmpty()) c.date = v; }
    }

    /** Lati nazionali di un valore: il paese si ricava dalla cartella dell'immagine. */
    public static List<Pic> national(String html, String base) {
        List<Pic> out = new ArrayList<>(); Set<String> seen = new HashSet<>(); String head = null;
        Matcher m = TOK.matcher(html);
        while (m.find()) {
            String t = m.group();
            if (m.group(2) != null) { String c = country(text(m.group(2))); if (c != null) head = c; continue; }
            if (!t.regionMatches(true, 0, "<img", 0, 4)) continue;
            String s = src(t), u = s == null ? null : abs(base, s);
            if (!photo(u) || !u.contains("/coins/") || !seen.add(u)) continue;
            Matcher f = Pattern.compile("/img/([a-z]{2})/").matcher(u);
            Pic p = new Pic(); p.url = u; p.file = fileOf(u);
            p.country = f.find() ? FOLDER.get(f.group(1)) : head;
            if (p.country != null) out.add(p);
        }
        return out;
    }

    public static List<Common> common(String html, String base) {
        List<Common> out = new ArrayList<>(); Set<String> seen = new HashSet<>();
        Matcher m = Pattern.compile("(?i)<img\\b[^>]*>").matcher(html);
        while (m.find()) {
            String s = src(m.group()), u = s == null ? null : abs(base, s);
            if (!photo(u) || !u.contains("/coins/") || u.matches(".*/img/[a-z]{2}/.*") || !seen.add(u)) continue;
            String f = plain(fileOf(u) + " " + (attr(m.group(), "alt") == null ? "" : attr(m.group(), "alt")));
            Matcher d = Pattern.compile("(?<!\\d)(50|20|10|5|2|1)[ _-]?(euro|cent|c(?![a-z]))").matcher(f);
            if (!d.find()) continue;
            Common c = new Common(); c.url = u;
            c.den = d.group(1) + (d.group(2).startsWith("e") ? "e" : "c");
            c.old = f.matches(".*(old|1999|vecchi|precedent|first|prima).*");
            out.add(c);
        }
        return out;
    }

    /** Abbina le foto di un paese alle sue serie: per numero se coincidono, altrimenti per anno nel nome. */
    public static int[] series(List<String> files, int[] from, int[] to) {
        int n = files.size(), k = from.length; int[] o = new int[n];
        Arrays.fill(o, -1);
        if (n == k) { for (int i = 0; i < n; i++) o[i] = i; return o; }
        for (int i = 0; i < n; i++) {
            Matcher m = Pattern.compile("(19|20)\\d\\d").matcher(files.get(i));
            int y = m.find() ? Integer.parseInt(m.group()) : 0;
            for (int s = 0; s < k; s++) if (y >= from[s] && y <= to[s] && (o[i] < 0 || from[s] == y)) o[i] = s;
            if (y == 0 && i < k) o[i] = i;
        }
        return o;
    }

    private static final Set<String> KNOWN = new HashSet<>(Arrays.asList(("lira lire italiane italiana italia italy italian prima seconda terza quarta small grande piccola coin coins moneta of the from di da e d r o obverse reverse dritto rovescio "
        + "fronte retro front back vorderseite rueckseite ruckseite avers revers av rv minerva vulcano swiss switzerland schweiz svizzera suisse chf franc francs franken franchi rappen rp fr sfr centimes helvetia km s x jpg png circulation copy detail it ch serie republic repubblica kingdom").split(" ")));

    /** Capisce valore, anno e lato dal nome del file; null se il nome non e' chiaro (meglio saltare che sbagliare). */
    public static Guess commons(String title, String area, int catYear, String catDen) {
        String n = title.replaceFirst("^File:", "").replaceAll("(?i)\\.(jpe?g|png|webp|tiff?)$", ""), p = " " + plain(n).replace('_', ' ').replace("½", " 1/2 ").replace("1-2 ", "1/2 ") + " ";
        Guess g = new Guess(); g.area = area;
        if (p.contains("serie-") || p.contains(" set ") || p.contains("lotto") || p.contains("collection")) return null;
        Matcher y = Pattern.compile("(?<!\\d)(1[89]\\d\\d|200[01])(?!\\d)").matcher(p);
        while (y.find()) { int v = Integer.parseInt(y.group()); if (g.year != 0 && g.year != v) return null; g.year = v; }
        if (g.year == 0) g.year = catYear;
        String q = p.replaceAll("(?<!\\d)(1[89]\\d\\d|200[01])(?!\\d)", " ");
        Matcher d = area.equals("ITL") ? Pattern.compile("(?:(?<![\\d/])(1000|500|200|100|50|20|10|5|2|1) ?-?lir[ae])|(?:lir[ae][ -]?\\(?(1000|500|200|100|50|20|10|5|2|1)(?!\\d))|(?:\\((1000|500|200|100|50|20|10|5|2|1) lir[ae]\\))").matcher(q)
            : Pattern.compile("(?<![\\d/])(1/2|100|50|20|10|5|2|1) ?(chf|fr\\b|francs?|franken|franchi|sfr|rappen|rp|centimes?)").matcher(q);
        if (d.find()) {
            if (area.equals("ITL")) g.den = (d.group(1) != null ? d.group(1) : d.group(2) != null ? d.group(2) : d.group(3)) + "l";
            else {
                boolean rap = d.group(2).startsWith("ra") || d.group(2).equals("rp") || d.group(2).startsWith("ce");
                g.den = d.group(1).equals("1/2") ? "50r" : d.group(1) + (rap ? "r" : "f");
            }
        } else g.den = catDen;
        if (g.den == null) return null;
        if (p.matches(".*(obv|dritto|\\(o\\)|avers|vorderseite|fronte| av ).*")) g.side = 'O';
        else if (p.matches(".*(rev|rovescio|\\(r\\)|ruckseite|rueckseite|retro| rv ).*")) g.side = 'R';
        for (String w : q.replaceAll("[^a-z]+", " ").trim().split(" ")) if (w.length() > 1 && !KNOWN.contains(w)) g.words.add(w);
        return g;
    }
}
