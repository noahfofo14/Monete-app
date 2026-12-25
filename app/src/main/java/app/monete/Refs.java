package app.monete;

import app.monete.core.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.json.*;

/** Archivio delle immagini di riferimento con le loro impronte. */
final class Refs {
    static final class Ref { String key, credit = ""; List<String> types = new ArrayList<>(); char side; String common; boolean old; float[] desc, emb; }
    final Store st;
    final List<Ref> list = new ArrayList<>();
    final Map<String, JSONObject> types = new LinkedHashMap<>();

    Refs(Store st, String catalog) throws JSONException {
        this.st = st;
        JSONArray a = new JSONObject(catalog).getJSONArray("types");
        for (int i = 0; i < a.length(); i++) { JSONObject t = a.getJSONObject(i); types.put(t.getString("id"), t); }
        loadComm();
        try {
            JSONArray r = new JSONArray(st.text("refs.json", "[]"));
            for (int i = 0; i < r.length(); i++) {
                JSONObject o = r.getJSONObject(i);
                Ref f = new Ref();
                f.key = o.getString("k"); f.side = o.getString("s").charAt(0); f.credit = o.optString("cr");
                f.common = o.has("cm") ? o.getString("cm") : null; f.old = o.optBoolean("old");
                JSONArray t = o.getJSONArray("t");
                for (int j = 0; j < t.length(); j++) f.types.add(t.getString(j));
                if (read(f)) list.add(f);
            }
        } catch (JSONException ignored) { }
    }

    void loadComm() throws JSONException {
        JSONArray c = new JSONArray(st.text("comm.json", "[]"));
        for (int i = 0; i < c.length(); i++) {
            JSONObject o = c.getJSONObject(i);
            types.put(o.getString("id"), new JSONObject().put("id", o.getString("id")).put("a", "EUR").put("c", o.getString("c")).put("d", "2e").put("v", 200).put("from", o.getInt("y")).put("to", o.getInt("y")).put("com", 1));
        }
    }

    synchronized boolean has(String key) { for (Ref r : list) if (r.key.equals(key)) return true; return false; }
    synchronized List<Ref> snapshot() { return new ArrayList<>(list); }
    File img(String key) { return st.f("refs/" + key + ".jpg"); }

    synchronized void add(Ref r) throws IOException {
        for (Iterator<Ref> i = list.iterator(); i.hasNext(); ) if (i.next().key.equals(r.key)) i.remove();
        int e = r.emb == null ? 0 : r.emb.length;
        ByteBuffer b = ByteBuffer.allocate(8 + 4 * (Desc.LEN + e)).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(Desc.LEN).putInt(e);
        for (float v : r.desc) b.putFloat(v);
        if (r.emb != null) for (float v : r.emb) b.putFloat(v);
        File f = st.f("idx/" + r.key + ".bin");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(b.array()); }
        list.add(r);
    }

    private boolean read(Ref r) {
        try {
            ByteBuffer b = ByteBuffer.wrap(Store.bytes(st.f("idx/" + r.key + ".bin"))).order(ByteOrder.LITTLE_ENDIAN);
            int d = b.getInt(), e = b.getInt();
            if (d != Desc.LEN) return false;
            r.desc = new float[d];
            for (int i = 0; i < d; i++) r.desc[i] = b.getFloat();
            if (e > 0) { r.emb = new float[e]; for (int i = 0; i < e; i++) r.emb[i] = b.getFloat(); }
            return true;
        } catch (IOException | BufferUnderflowException x) { return false; }
    }

    synchronized void save() throws IOException, JSONException {
        JSONArray a = new JSONArray();
        for (Ref r : list) {
            JSONObject o = new JSONObject().put("k", r.key).put("s", String.valueOf(r.side)).put("t", new JSONArray(r.types)).put("cr", r.credit);
            if (r.common != null) o.put("cm", r.common).put("old", r.old);
            a.put(o);
        }
        st.write("refs.json", a.toString());
    }

    /** Immagini per l'album: una per lato, preferendo le fonti ufficiali alle foto dell'utente. */
    synchronized JSONObject forUi() throws JSONException {
        JSONObject o = new JSONObject();
        for (Ref r : list) {
            if (r.common != null || !img(r.key).exists()) continue;
            for (String t : r.types) {
                JSONObject x = o.optJSONObject(t);
                if (x == null) o.put(t, x = new JSONObject());
                String s = String.valueOf(r.side);
                if (!x.has(s)) x.put(s, "refs/" + r.key + ".jpg");
            }
        }
        for (Ref r : list) if (r.common != null && !r.old) for (Map.Entry<String, JSONObject> e : types.entrySet())
            if (e.getValue().optString("a").equals("EUR") && e.getValue().optString("d").equals(r.common) && o.has(e.getKey())) o.getJSONObject(e.getKey()).put("R", "refs/" + r.key + ".jpg");
        return o;
    }
}
