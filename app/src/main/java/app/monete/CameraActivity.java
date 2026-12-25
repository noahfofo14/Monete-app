package app.monete;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.camera.core.*;
import androidx.camera.view.*;
import androidx.core.content.ContextCompat;
import java.io.File;

/** Due scatti guidati: fronte, poi retro girando la moneta come una pagina. */
public class CameraActivity extends ComponentActivity {
    /** Lato del ritaglio salvato, rispetto al diametro della guida. */
    static final float MARGIN = 1.35f;
    private static final float CX = .5f, CY = .42f, CR = .36f;
    private LifecycleCameraController cam;
    private PreviewView view;
    private TextView title, hint, skip;
    private View shot;
    private String front;
    private boolean torch;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        view = new PreviewView(this);
        view.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        root.addView(new Guide(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(20), dp(20), dp(20), 0);
        title = label(22, true); hint = label(16, false);
        top.addView(title); top.addView(hint);
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        FrameLayout bar = new FrameLayout(this);
        TextView light = label(16, true);
        light.setText("Luce"); light.setGravity(Gravity.CENTER); light.setMinHeight(dp(56));
        light.setOnClickListener(v -> { torch = !torch; cam.enableTorch(torch); light.setText(torch ? "Luce accesa" : "Luce"); });
        bar.addView(light, new FrameLayout.LayoutParams(dp(110), dp(56), Gravity.START | Gravity.CENTER_VERTICAL));
        shot = new Shutter(this);
        shot.setContentDescription("Scatta");
        shot.setOnClickListener(v -> shoot());
        bar.addView(shot, new FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER));
        skip = label(16, true);
        skip.setGravity(Gravity.CENTER); skip.setMinHeight(dp(56));
        skip.setOnClickListener(v -> { if (front == null) { setResult(Activity.RESULT_CANCELED); finish(); } else done(null); });
        bar.addView(skip, new FrameLayout.LayoutParams(dp(110), dp(56), Gravity.END | Gravity.CENTER_VERTICAL));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, dp(110), Gravity.BOTTOM);
        p.setMargins(dp(16), 0, dp(16), dp(28));
        root.addView(bar, p);
        setContentView(root);
        step();

        cam = new LifecycleCameraController(this);
        cam.setEnabledUseCases(CameraController.IMAGE_CAPTURE);
        cam.setImageCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY);
        cam.setTapToFocusEnabled(true);
        cam.bindToLifecycle(this);
        view.setController(cam);
        // con un po' di zoom si resta alla distanza in cui il telefono mette a fuoco
        cam.getInitializationFuture().addListener(() -> cam.setZoomRatio(2f), ContextCompat.getMainExecutor(this));
    }

    private TextView label(int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(sp); t.setShadowLayer(6, 0, 1, Color.BLACK);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void step() {
        boolean f = front == null;
        title.setText(f ? "Fronte" : "Retro");
        hint.setText(f ? "Riempi il cerchio con la moneta. Tocca per mettere a fuoco." : "Gira la moneta come la pagina di un libro, senza ruotarla.");
        skip.setText(f ? "Annulla" : "Salta il retro");
    }

    private void shoot() {
        shot.setEnabled(false);
        cam.takePicture(ContextCompat.getMainExecutor(this), new ImageCapture.OnImageCapturedCallback() {
            @Override public void onCaptureSuccess(@NonNull ImageProxy im) {
                try {
                    Bitmap b = im.toBitmap();
                    Rect r = im.getCropRect();
                    Matrix m = new Matrix();
                    m.postRotate(im.getImageInfo().getRotationDegrees());
                    b = Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height(), m, true);
                    float k = (float) b.getWidth() / view.getWidth(), rad = CR * b.getWidth() * MARGIN, cx = CX * b.getWidth(), cy = CY * view.getHeight() * k;
                    int side = Math.round(Math.min(1400, rad * 2));
                    Bitmap o = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
                    Matrix q = new Matrix();
                    q.postTranslate(-cx, -cy); q.postScale(side / (2 * rad), side / (2 * rad)); q.postTranslate(side / 2f, side / 2f);
                    new Canvas(o).drawBitmap(b, q, new Paint(Paint.FILTER_BITMAP_FLAG));
                    File f = new File(getCacheDir(), (front == null ? "front" : "back") + ".jpg");
                    Bmp.save(o, f, 94);
                    if (front == null) { front = f.getPath(); step(); shot.setEnabled(true); } else done(f.getPath());
                } catch (Exception | OutOfMemoryError e) { fail(); } finally { im.close(); }
            }
            @Override public void onError(@NonNull ImageCaptureException e) { fail(); }
        });
    }
    private void fail() { shot.setEnabled(true); Toast.makeText(this, "Scatto non riuscito. Riprova.", Toast.LENGTH_LONG).show(); }
    private void done(String back) { setResult(Activity.RESULT_OK, new Intent().putExtra("front", front).putExtra("back", back)); finish(); }

    private static final class Guide extends View {
        private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        Guide(android.content.Context c) { super(c); dark.setColor(0x99000000); ring.setColor(Color.WHITE); ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(3 * c.getResources().getDisplayMetrics().density); }
        @Override protected void onDraw(@NonNull Canvas c) {
            float x = getWidth() * CX, y = getHeight() * CY, r = getWidth() * CR;
            Path p = new Path();
            p.setFillType(Path.FillType.EVEN_ODD);
            p.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW); p.addCircle(x, y, r * 1.12f, Path.Direction.CW);
            c.drawPath(p, dark); c.drawCircle(x, y, r, ring);
        }
    }
    private static final class Shutter extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Shutter(android.content.Context c) { super(c); setFocusable(true); }
        @Override public void setEnabled(boolean e) { super.setEnabled(e); setAlpha(e ? 1 : .4f); }
        @Override protected void onDraw(@NonNull Canvas c) {
            float r = getWidth() / 2f;
            p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r * .1f); c.drawCircle(r, r, r * .92f, p);
            p.setStyle(Paint.Style.FILL); c.drawCircle(r, r, r * .76f, p);
        }
    }
}
