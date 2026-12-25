package app.monete;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.zip.*;
import org.json.JSONObject;

/** File dell'app: collezione, foto, immagini di riferimento. */
final class Store {
    final File root;
    Store(Context c) { root = new File(c.getFilesDir(), "data"); root.mkdirs(); }
    File f(String p) { return new File(root, p); }

    static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[65536]; int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        return o.toByteArray();
    }
    static byte[] bytes(File f) throws IOException { try (InputStream i = new FileInputStream(f)) { return all(i); } }

    String text(String p, String def) {
        try { return new String(bytes(f(p)), StandardCharsets.UTF_8); } catch (IOException e) { return def; }
    }
    /** Scrive su un file provvisorio e poi lo sostituisce: un'interruzione non rovina la collezione. */
    synchronized void write(String p, String s) throws IOException {
        File t = f(p), n = f(p + ".tmp");
        try (FileOutputStream o = new FileOutputStream(n)) { o.write(s.getBytes(StandardCharsets.UTF_8)); o.getFD().sync(); }
        Files.move(n.toPath(), t.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    void exportTo(OutputStream out) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(out))) {
            put(z, "collection.json", text("collection.json", "{}").getBytes(StandardCharsets.UTF_8));
            File[] l = f("photos").listFiles();
            if (l != null) for (File p : l) put(z, "photos/" + p.getName(), bytes(p));
        }
    }
    private static void put(ZipOutputStream z, String n, byte[] b) throws IOException { z.putNextEntry(new ZipEntry(n)); z.write(b); z.closeEntry(); }

    /** Controlla tutto il file prima di sostituire la collezione. */
    void importFrom(InputStream in) throws Exception {
        String json = null;
        File tmp = f("import");
        wipe(tmp);
        tmp.mkdirs();
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(in))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = e.getName();
                if (n.equals("collection.json")) json = new String(all(z), StandardCharsets.UTF_8);
                else if (n.matches("photos/[A-Za-z0-9_-]+\\.jpg")) try (OutputStream o = new FileOutputStream(new File(tmp, n.substring(7)))) { o.write(all(z)); }
            }
        }
        if (json == null || new JSONObject(json).optJSONArray("coins") == null) { wipe(tmp); throw new IOException("Questo file non è una copia della collezione."); }
        f("photos").mkdirs();
        File[] l = tmp.listFiles();
        if (l != null) for (File p : l) Files.move(p.toPath(), f("photos/" + p.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
        write("collection.json", json);
        wipe(tmp);
    }
    static void wipe(File d) { File[] l = d.listFiles(); if (l != null) for (File x : l) wipe(x); d.delete(); }
}
