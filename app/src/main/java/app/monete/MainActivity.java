package app.monete;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.*;
import androidx.activity.*;
import androidx.activity.result.*;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.webkit.WebViewAssetLoader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends ComponentActivity {
    private static final String HOST = "https://appassets.androidplatform.net/";
    private WebView web;
    private Store st;
    private Refs refs;
    private Engine eng;
    private volatile boolean busy;
    private int waiting;
    private final ExecutorService io = Executors.newSingleThreadExecutor(), bg = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<Intent> cam;
    private ActivityResultLauncher<String> perm, out;
    private ActivityResultLauncher<PickVisualMediaRequest> pick;
    private ActivityResultLauncher<String[]> in;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Store(this);
        cam = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            Intent d = r.getData();
            if (r.getResultCode() != RESULT_OK || d == null) { reply(waiting, true, null); return; }
            try { reply(waiting, true, new JSONObject().put("front", d.getStringExtra("front")).put("back", d.getStringExtra("back")).put("guided", true)); } catch (JSONException e) { reply(waiting, false, e.getMessage()); }
        });
        perm = registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> { if (ok) cam.launch(new Intent(this, CameraActivity.class)); else reply(waiting, false, "Serve il permesso per usare la fotocamera. Puoi darlo dalle impostazioni del telefono."); });
        pick = registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(2), l -> io.execute(() -> {
            try {
                if (l.isEmpty()) { reply(waiting, true, null); return; }
                JSONObject o = new JSONObject().put("guided", false);
                for (int i = 0; i < Math.min(2, l.size()); i++) { File f = new File(getCacheDir(), "pick" + i); try (InputStream s = getContentResolver().openInputStream(l.get(i)); OutputStream w = new FileOutputStream(f)) { w.write(Store.all(s)); } o.put(i == 0 ? "front" : "back", f.getPath()); }
                reply(waiting, true, o);
            } catch (Exception e) { reply(waiting, false, "Non riesco ad aprire la foto."); }
        }));
        out = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/zip"), u -> io.execute(() -> {
            if (u == null) { reply(waiting, true, false); return; }
            try (OutputStream o = getContentResolver().openOutputStream(u)) { st.exportTo(o); reply(waiting, true, true); } catch (Exception e) { reply(waiting, false, "Copia non riuscita: " + e.getMessage()); }
        }));
        in = registerForActivityResult(new ActivityResultContracts.OpenDocument(), u -> io.execute(() -> {
            if (u == null) { reply(waiting, true, false); return; }
            try (InputStream i = getContentResolver().openInputStream(u)) { st.importFrom(i); reply(waiting, true, true); } catch (Exception e) { reply(waiting, false, e.getMessage()); }
        }));

        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setTextZoom(100);
        WebViewAssetLoader al = new WebViewAssetLoader.Builder().addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).addPathHandler("/files/", new WebViewAssetLoader.InternalStoragePathHandler(this, st.root)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return al.shouldInterceptRequest(r.getUrl()); }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !r.getUrl().toString().startsWith(HOST); }
        });
        web.addJavascriptInterface(new Bridge(), "MoneteNative");
        setContentView(web);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { web.evaluateJavascript("window.__back?__back():false", v -> { if (!"true".equals(v)) finish(); }); }
        });
        io.execute(this::open);
        web.loadUrl(HOST + "assets/www/index.html");
    }

    /** Carica l'archivio e toglie le foto rimaste da riconoscimenti non salvati. */
    private void open() {
        try {
            String cat;
            try (InputStream i = getAssets().open("www/catalog.json")) { cat = new String(Store.all(i), StandardCharsets.UTF_8); }
            refs = new Refs(st, cat);
            eng = new Engine(refs, st);
            Store.wipe(st.f("work"));
            String c = st.text("collection.json", "");
            File[] l = st.f("photos").listFiles();
            if (l != null) for (File f : l) if (!c.contains(f.getName())) f.delete();
        } catch (Exception e) { android.util.Log.e("Monete", "avvio", e); }
    }

    private void js(String s) { runOnUiThread(() -> web.evaluateJavascript(s, null)); }
    private void reply(int id, boolean ok, Object v) { js("__r(" + id + "," + ok + "," + (v == null ? "null" : v instanceof String ? JSONObject.quote((String) v) : v.toString()) + ")"); }

    private final class Bridge {
        @JavascriptInterface public void call(int id, String m, String args) {
            io.execute(() -> {
                try {
                    if (refs == null) throw new Exception("L'archivio non si apre. Chiudi e riapri l'app.");
                    handle(id, m, new JSONObject(args));
                } catch (OutOfMemoryError e) { reply(id, false, "Memoria insufficiente. Chiudi altre app e riprova."); }
                catch (Exception e) { android.util.Log.e("Monete", m, e); reply(id, false, e.getMessage() == null ? "Qualcosa non ha funzionato. Riprova." : e.getMessage()); }
            });
        }
    }

    private void handle(int id, String m, JSONObject a) throws Exception {
        switch (m) {
            case "load": reply(id, true, new JSONObject(st.text("collection.json", "{}"))); break;
            case "save": st.write("collection.json", a.put("v", 1).toString()); reply(id, true, true); break;
            case "status": reply(id, true, busy ? new JSONObject().put("state", "run").put("step", "Riprendo…") : Setup.status(refs, st)); break;
            case "refs": reply(id, true, new JSONObject().put("refs", refs.forUi()).put("comm", new JSONArray(st.text("comm.json", "[]")))); break;
            case "setup": setup(); reply(id, true, true); break;
            case "recognize": reply(id, true, eng.recognize(a)); break;
            case "prepare": reply(id, true, eng.prepare(a)); break;
            case "learn": eng.learn(a); reply(id, true, true); break;
            case "rm": { JSONArray f = a.getJSONArray("files"); for (int i = 0; i < f.length(); i++) if (f.getString(i).matches("photos/[A-Za-z0-9_-]+\\.jpg")) st.f(f.getString(i)).delete(); reply(id, true, true); break; }
            case "credits": { Set<String> s = new TreeSet<>(); for (Refs.Ref r : refs.snapshot()) if (!r.credit.isEmpty()) s.add(r.credit); reply(id, true, new JSONArray(s)); break; }
            case "open": { Uri u = Uri.parse(a.getString("url")); if ("https".equals(u.getScheme())) ui(() -> { try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException ignored) { } }); reply(id, true, true); break; }
            case "share": { String t = a.getString("text"); ui(() -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Condividi"))); reply(id, true, true); break; }
            case "shoot": waiting = id; ui(() -> { if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) cam.launch(new Intent(this, CameraActivity.class)); else perm.launch(Manifest.permission.CAMERA); }); break;
            case "pick": waiting = id; ui(() -> pick.launch(new PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build())); break;
            case "export": waiting = id; ui(() -> out.launch("monete-copia.zip")); break;
            case "import": waiting = id; ui(() -> in.launch(new String[]{"application/zip", "application/octet-stream"})); break;
            default: throw new Exception("Azione sconosciuta: " + m);
        }
    }
    private void ui(Runnable r) { runOnUiThread(r); }

    private void setup() {
        if (busy) return;
        busy = true;
        ui(() -> getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        bg.execute(() -> {
            JSONObject end = new JSONObject();
            try {
                try { new Setup(refs, st, eng, s -> js("__e('setup'," + s + ")")).run(); end = Setup.status(refs, st); }
                catch (Exception e) { android.util.Log.e("Monete", "setup", e); end.put("state", "part").put("error", e.getMessage() == null ? "Errore di rete." : e.getMessage()); }
                end.put("done", true);
            } catch (JSONException ignored) { }
            busy = false;
            ui(() -> getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
            js("__e('setup'," + end + ")");
        });
    }

    @Override protected void onDestroy() { super.onDestroy(); io.shutdown(); bg.shutdownNow(); web.destroy(); }
}
