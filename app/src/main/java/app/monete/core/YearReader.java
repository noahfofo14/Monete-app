package app.monete.core;

import java.util.*;

/** Ricava l'anno dai frammenti di testo letti sulla moneta, tenendo solo gli anni possibili per quel tipo. */
public final class YearReader {
    public static final class Guess { public int year; public float score; public boolean sure; }

    static String digits(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= '0' && c <= '9') b.append(c);
            else switch (c) {
                case 'O': case 'o': case 'Q': case 'D': b.append('0'); break;
                case 'I': case 'l': case '|': case 'i': case '!': b.append('1'); break;
                case 'Z': case 'z': b.append('2'); break;
                case 'S': case 's': b.append('5'); break;
                case 'G': case 'b': b.append('6'); break;
                case 'B': b.append('8'); break;
                case 'g': case 'q': b.append('9'); break;
                case ' ': case '.': case '·': case '-': break;
                default: b.append('x');
            }
        }
        return b.toString();
    }

    public static List<Guess> rank(List<String> texts, int from, int to) {
        Map<Integer, Float> m = new TreeMap<>();
        for (String raw : texts) for (String t : raw.split("\\n")) {
            String d = digits(t);
            int real = 0;
            for (char c : t.toCharArray()) if (c >= '0' && c <= '9') real++;
            if (real == 0) continue;
            for (int y = from; y <= to; y++) {
                String s = Integer.toString(y);
                float v = 0;
                if (t.contains(s)) v = 4;
                else if (d.contains(s)) v = real >= 2 ? 2.2f : .6f;
                else for (int i = 0; i + 4 <= d.length(); i++) {
                    int same = 0;
                    for (int k = 0; k < 4; k++) if (d.charAt(i + k) == s.charAt(k)) same++;
                    if (same == 3) v = Math.max(v, .7f);
                }
                if (v == 0 && d.length() == 3 && s.endsWith(d)) v = 1.2f;
                if (v == 0 && d.length() == 2 && real == 2 && s.endsWith(d)) v = .5f;
                if (v > 0) m.merge(y, v, Float::sum);
            }
        }
        List<Guess> o = new ArrayList<>();
        for (Map.Entry<Integer, Float> e : m.entrySet()) { Guess g = new Guess(); g.year = e.getKey(); g.score = e.getValue(); o.add(g); }
        o.sort((a, b) -> Float.compare(b.score, a.score));
        if (!o.isEmpty()) o.get(0).sure = o.get(0).score >= 4 && (o.size() == 1 || o.get(0).score > 1.6f * o.get(1).score);
        return o;
    }
}
