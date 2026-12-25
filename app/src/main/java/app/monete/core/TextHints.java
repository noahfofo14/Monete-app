package app.monete.core;

import java.util.*;
import java.util.regex.*;

/** Indizi dal testo letto: valuta, valore e anno spostano la classifica ma non la decidono da soli. */
public final class TextHints {
    private final String all;
    private final int year;
    private final Set<String> dens = new HashSet<>();

    public TextHints(List<String> texts, int now) {
        StringBuilder b = new StringBuilder();
        for (String t : texts) b.append(' ').append(t.toUpperCase(Locale.ROOT).replace('\n', ' '));
        all = b.toString();
        List<YearReader.Guess> y = YearReader.rank(texts, 1850, now);
        year = !y.isEmpty() && y.get(0).sure ? y.get(0).year : 0;
        find("(?<!\\d)(1000|500|200|100|50|20|10|5|2|1) ?LIR[EA]", "l");
        find("L\\. ?(1000|500|200|100|50|20|10|5|2|1)(?!\\d)", "l");
        find("(?<!\\d)(50|20|10|5|2|1) ?(?:EURO ?)?CENT", "c");
        find("(?<![\\d/])(1|2) ?EURO(?! ?C)", "e");
        find("(?<![\\d/])(5|2|1) ?FR(?![A-Z])", "f");
    }
    private void find(String re, String unit) { Matcher m = Pattern.compile(re).matcher(all); while (m.find()) dens.add(m.group(1) + unit); }

    public int year() { return year; }

    public float bonus(String area, String den, int from, int to) {
        float b = 0;
        boolean it = all.contains("REPVB") || all.contains("LIRE") || all.contains("ITALIANA"), ch = all.contains("HELVET") || all.contains("CONFOED"), eu = all.contains("EURO");
        if (it || ch || eu) b += (area.equals("ITL") && it) || (area.equals("CHF") && ch) || (area.equals("EUR") && eu) ? .6f : -.6f;
        if (!dens.isEmpty()) b += dens.contains(den) ? .9f : -.3f;
        if (year > 0) b += year >= from && year <= to ? .5f : -.9f;
        return b;
    }
}
