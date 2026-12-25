package app.monete;

import android.graphics.*;
import androidx.exifinterface.media.ExifInterface;
import app.monete.core.Circle;
import app.monete.core.Img;
import java.io.*;

/** Operazioni sulle immagini. */
final class Bmp {
    static final int REF = 320, REF_R = 150, PHOTO = 640, PHOTO_R = 300;

    static Bitmap load(byte[] data, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0) return null;
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = s;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) return null;
        int deg = 0;
        try { deg = new ExifInterface(new ByteArrayInputStream(data)).getRotationDegrees(); } catch (IOException ignored) { }
        float k = Math.min(1f, (float) max / Math.max(b.getWidth(), b.getHeight()));
        Matrix m = new Matrix();
        m.postScale(k, k);
        m.postRotate(deg);
        Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        if (!r.hasAlpha()) return r;
        Bitmap w = Bitmap.createBitmap(r.getWidth(), r.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(w);
        c.drawColor(Color.WHITE);
        c.drawBitmap(r, 0, 0, null);
        return w;
    }

    static Img gray(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        return Img.fromArgb(px, w, h);
    }

    /** Moneta centrata e raddrizzata: deg e' la rotazione oraria della foto. */
    static Bitmap crop(Bitmap src, Circle c, int size, float coinR, float deg) {
        Bitmap o = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(o);
        k.drawColor(0xFF16302B);
        Matrix m = new Matrix();
        m.postTranslate(-c.x, -c.y);
        m.postRotate(-deg);
        m.postScale(coinR / c.r, coinR / c.r);
        m.postTranslate(size / 2f, size / 2f);
        k.drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return o;
    }

    static void save(Bitmap b, File f, int q) throws IOException {
        File d = f.getParentFile();
        if (d != null) d.mkdirs();
        try (OutputStream o = new BufferedOutputStream(new FileOutputStream(f))) { b.compress(Bitmap.CompressFormat.JPEG, q, o); }
    }
}
