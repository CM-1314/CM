package com.kongzan.formatmaster.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** 图片格式互转，顺手处理 EXIF 旋转和超大图缩放。 */
public final class ImageTool {

    private ImageTool() { }

    public static File run(Context ctx, Uri uri, File out, String format, int quality, int maxEdge,
                           Progress cb) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new Exception("这张图片读不出来");
        }
        if (cb != null) cb.onProgress(0.1f, "正在读取图片");

        int sample = 1;
        int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
        int target = maxEdge > 0 ? maxEdge : 4096;
        while (longEdge / sample > target * 2) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bitmap == null) throw new Exception("这张图片读不出来");

        try {
            if (cb != null) cb.onProgress(0.45f, "正在处理像素");
            bitmap = applyRotation(ctx, uri, bitmap);
            if (maxEdge > 0) {
                int l = Math.max(bitmap.getWidth(), bitmap.getHeight());
                if (l > maxEdge) {
                    float scale = maxEdge / (float) l;
                    Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                            Math.max(1, Math.round(bitmap.getWidth() * scale)),
                            Math.max(1, Math.round(bitmap.getHeight() * scale)), true);
                    if (scaled != bitmap) bitmap.recycle();
                    bitmap = scaled;
                }
            }

            Bitmap.CompressFormat cf;
            if ("JPG".equalsIgnoreCase(format)) {
                cf = Bitmap.CompressFormat.JPEG;
            } else if ("WEBP".equalsIgnoreCase(format)) {
                cf = Bitmap.CompressFormat.WEBP;
            } else {
                cf = Bitmap.CompressFormat.PNG;
            }

            if (cf == Bitmap.CompressFormat.JPEG) {
                Bitmap flat = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(),
                        Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(flat);
                c.drawColor(Color.WHITE);
                c.drawBitmap(bitmap, 0, 0, null);
                bitmap.recycle();
                bitmap = flat;
            }

            FileOutputStream fos = new FileOutputStream(out);
            try {
                bitmap.compress(cf, Math.max(1, Math.min(100, quality)), fos);
                fos.flush();
            } finally {
                try { fos.close(); } catch (Exception ignored) { }
            }
            if (cb != null) cb.onProgress(1f, "完成");
            return out;
        } finally {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
        }
    }

    public static Bitmap applyRotation(Context ctx, Uri uri, Bitmap src) {
        int orientation = 0;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            ExifInterface exif = new ExifInterface(in);
            orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception ignored) { }
        int degrees;
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: degrees = 90; break;
            case ExifInterface.ORIENTATION_ROTATE_180: degrees = 180; break;
            case ExifInterface.ORIENTATION_ROTATE_270: degrees = 270; break;
            default: degrees = 0;
        }
        if (degrees == 0) return src;
        Matrix m = new Matrix();
        m.postRotate(degrees);
        Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        if (out != src) src.recycle();
        return out;
    }
}
