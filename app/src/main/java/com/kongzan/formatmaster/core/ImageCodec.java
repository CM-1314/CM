package com.kongzan.formatmaster.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 系统 Bitmap 不直接支持的几种编码：BMP、ICO、单帧 GIF，以及读取图片成 Bitmap 的小helper。
 * encodeBmp / encodeIco 是纯 Java，可单测。
 */
public final class ImageCodec {

    private ImageCodec() { }

    // ------------------------------------------------------------------ 读图

    public static Bitmap loadBitmap(Context ctx, Uri uri, int maxEdge) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new Exception("这张图片读不出来");
        int target = maxEdge > 0 ? maxEdge : Math.max(bounds.outWidth, bounds.outHeight);
        int sample = 1;
        int longEdge = Math.max(bounds.outWidth, bounds.outHeight);
        while (longEdge / sample > target * 2) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bmp;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new Exception("这张图片读不出来");
        bmp = ImageTool.applyRotation(ctx, uri, bmp);
        if (maxEdge > 0) {
            int l = Math.max(bmp.getWidth(), bmp.getHeight());
            if (l > maxEdge) {
                float sc = maxEdge / (float) l;
                Bitmap s = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * sc)),
                        Math.max(1, Math.round(bmp.getHeight() * sc)), true);
                if (s != bmp) bmp.recycle();
                bmp = s;
            }
        }
        return bmp;
    }

    /** 读取图片并压成指定边长以内的方形/等比 Bitmap（给 ICO 用）。 */
    public static Bitmap loadScaled(Context ctx, Uri uri, int size) throws Exception {
        Bitmap src = loadBitmap(ctx, uri, Math.max(256, size));
        int w = src.getWidth(), h = src.getHeight();
        int side = Math.max(w, h);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.TRANSPARENT);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float scale = size / (float) side;
        int dw = Math.max(1, Math.round(w * scale));
        int dh = Math.max(1, Math.round(h * scale));
        int left = (size - dw) / 2, top = (size - dh) / 2;
        c.drawBitmap(src, null, new Rect(left, top, left + dw, top + dh), p);
        if (src != out) src.recycle();
        return out;
    }

    // ------------------------------------------------------------------ BMP

    /** 24 位 BMP（BGR，行 4 字节对齐，自下而上）。透明像素铺白底。 */
    public static byte[] encodeBmp(int[] px, int w, int h) {
        if (w <= 0 || h <= 0) throw new IllegalArgumentException("尺寸不对");
        int stride = (w * 3 + 3) & ~3;
        int dataSize = stride * h;
        int fileSize = 54 + dataSize;
        byte[] out = new byte[fileSize];
        // BITMAPFILEHEADER
        out[0] = 'B'; out[1] = 'M';
        putInt(out, 2, fileSize);
        putInt(out, 10, 54);
        // BITMAPINFOHEADER
        putInt(out, 14, 40);
        putInt(out, 18, w);
        putInt(out, 22, h);
        putShort(out, 26, 1);
        putShort(out, 28, 24);
        putInt(out, 30, 0);
        putInt(out, 34, dataSize);
        putInt(out, 38, 2835);
        putInt(out, 42, 2835);
        for (int y = 0; y < h; y++) {
            int srcRow = y * w;
            int dstRow = 54 + (h - 1 - y) * stride;
            for (int x = 0; x < w; x++) {
                int c = px[srcRow + x];
                int a = (c >>> 24) & 0xFF;
                int r = (c >>> 16) & 0xFF, g = (c >>> 8) & 0xFF, b = c & 0xFF;
                if (a < 255) {
                    // 与白底合成
                    r = (r * a + 255 * (255 - a)) / 255;
                    g = (g * a + 255 * (255 - a)) / 255;
                    b = (b * a + 255 * (255 - a)) / 255;
                }
                int o = dstRow + x * 3;
                out[o] = (byte) b;
                out[o + 1] = (byte) g;
                out[o + 2] = (byte) r;
            }
        }
        return out;
    }

    private static void putInt(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >>> 8) & 0xFF);
        b[off + 2] = (byte) ((v >>> 16) & 0xFF);
        b[off + 3] = (byte) ((v >>> 24) & 0xFF);
    }

    private static void putShort(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >>> 8) & 0xFF);
    }

    // ------------------------------------------------------------------ ICO

    /** 把一个 PNG 字节流包成单图 ICO 容器（Vista+ 支持 PNG 压缩的图标帧）。 */
    public static byte[] encodeIco(byte[] png, int size) {
        if (png == null || png.length == 0) throw new IllegalArgumentException("PNG 内容为空");
        int w = size >= 256 ? 0 : size;
        byte[] out = new byte[22 + png.length];
        putShort(out, 0, 0);
        putShort(out, 2, 1);
        putShort(out, 4, 1);
        out[6] = (byte) w;
        out[7] = (byte) w;
        out[8] = 0;
        out[9] = 0;
        putShort(out, 10, 1);
        putShort(out, 12, 32);
        putInt(out, 14, png.length);
        putInt(out, 18, 22);
        System.arraycopy(png, 0, out, 22, png.length);
        return out;
    }

    // ------------------------------------------------------------------ 单帧 GIF

    public static byte[] encodeStaticGif(Bitmap bmp) throws Exception {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(w * h / 2 + 1024);
        GifEncoder enc = new GifEncoder(bos, w, h, 10);
        enc.addFrame(px);
        enc.finish();
        return bos.toByteArray();
    }

    // ------------------------------------------------------------------ 落盘辅助

    public static File writeBytes(Context ctx, String fileName, byte[] bytes) throws Exception {
        File dir = new File(ctx.getCacheDir(), "output");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        File f = new File(dir, fileName);
        try (OutputStream fos = new java.io.FileOutputStream(f)) {
            fos.write(bytes);
            fos.flush();
        }
        return f;
    }
}
