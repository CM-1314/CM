package com.kongzan.formatmaster.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 文本 → PDF、图片 → PDF、PDF → 图片。 */
public final class PdfTool {

    private static final int PAGE_W = 595;   // A4 @72dpi
    private static final int PAGE_H = 842;

    private PdfTool() { }

    public static final class PdfOut {
        public File file;
        public int pages;
        public boolean truncated;
    }

    public static final class ImagesOut {
        public List<File> files = new ArrayList<>();
        public int pages;
        public boolean truncated;
    }

    // ------------------------------------------------------------------ 文本 → PDF

    public static PdfOut textToPdf(Context ctx, Uri uri, String baseName, float fontPt,
                                  Progress cb) throws Exception {
        boolean[] trunc = {false};
        String text = TextIO.read(ctx, uri, 4 * 1024 * 1024, trunc);
        return textToPdfText(ctx, text, baseName, fontPt, trunc[0], cb);
    }

    /** 直接把一段文字排成 A4 PDF（已解码），给通用转换用。 */
    public static PdfOut textToPdfText(Context ctx, String text, String baseName, float fontPt,
                                      boolean alreadyTruncated, Progress cb) throws Exception {
        boolean[] trunc = {alreadyTruncated};
        if (text.length() > 400000) {
            text = text.substring(0, 400000);
            trunc[0] = true;
        }
        float margin = 46f;
        float lineH = fontPt * 1.72f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(fontPt);
        paint.setColor(0xFF1B1D21);
        float maxW = PAGE_W - margin * 2;

        List<String> lines = new ArrayList<>();
        String[] paras = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (String para : paras) {
            String s = para.replace("\t", "    ");
            if (s.isEmpty()) { lines.add(""); continue; }
            int start = 0;
            while (start < s.length()) {
                int n = paint.breakText(s, start, s.length(), true, maxW, null);
                if (n <= 0) n = 1;
                if (start + n < s.length()) {
                    int space = s.lastIndexOf(' ', start + n - 1);
                    if (space > start + n / 2 && s.charAt(start + n) != ' ') n = space - start + 1;
                }
                lines.add(s.substring(start, start + n));
                start += n;
            }
        }
        int perPage = Math.max(1, (int) ((PAGE_H - margin * 2) / lineH));
        int pageCount = Math.max(1, (int) Math.ceil(lines.size() / (double) perPage));
        if (pageCount > 300) {
            pageCount = 300;
            trunc[0] = true;
        }

        PdfDocument doc = new PdfDocument();
        try {
            for (int p = 0; p < pageCount; p++) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, p + 1).create();
                PdfDocument.Page page = doc.startPage(info);
                Canvas canvas = page.getCanvas();
                canvas.drawColor(Color.WHITE);
                float y = margin + fontPt;
                int from = p * perPage;
                int to = Math.min(lines.size(), from + perPage);
                for (int i = from; i < to; i++) {
                    String line = lines.get(i);
                    if (!line.isEmpty()) canvas.drawText(line, margin, y, paint);
                    y += lineH;
                }
                if (pageCount > 1) {
                    Paint foot = new Paint();
                    foot.setColor(0xFF9A9FA8);
                    foot.setTextSize(9f);
                    foot.setTextAlign(Paint.Align.CENTER);
                    canvas.drawText((p + 1) + " / " + pageCount, PAGE_W / 2f, PAGE_H - 22f, foot);
                }
                doc.finishPage(page);
                if (cb != null) cb.onProgress(0.1f + 0.8f * (p + 1) / pageCount, "正在排版第 " + (p + 1) + " 页");
            }
            PdfOut out = new PdfOut();
            out.pages = pageCount;
            out.truncated = trunc[0];
            out.file = FileGateway.output(ctx, baseName + ".pdf");
            try (FileOutputStream fos = new FileOutputStream(out.file)) {
                doc.writeTo(fos);
                fos.flush();
            }
            if (cb != null) cb.onProgress(1f, "完成");
            return out;
        } finally {
            doc.close();
        }
    }

    // ------------------------------------------------------------------ 图片 → PDF

    public static PdfOut imageToPdf(Context ctx, Uri uri, String baseName, boolean fitA4,
                                   Progress cb) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new Exception("这张图片读不出来");
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bmp;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new Exception("这张图片读不出来");
        try {
            if (cb != null) cb.onProgress(0.3f, "正在排版");
            bmp = rotateIfNeeded(ctx, uri, bmp);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            PdfOut out = new PdfOut();
            out.pages = 1;
            int pageW, pageH;
            RectF dest = new RectF();
            if (fitA4) {
                pageW = PAGE_W;
                pageH = PAGE_H;
                float margin = 28f;
                float availW = pageW - margin * 2, availH = pageH - margin * 2;
                float scale = Math.min(availW / bmp.getWidth(), availH / bmp.getHeight());
                float dw = bmp.getWidth() * scale, dh = bmp.getHeight() * scale;
                dest.set((pageW - dw) / 2f, (pageH - dh) / 2f, (pageW + dw) / 2f, (pageH + dh) / 2f);
            } else {
                pageW = PAGE_W;
                float ratio = bmp.getHeight() / (float) bmp.getWidth();
                pageH = Math.max(120, Math.min(6000, Math.round(PAGE_W * ratio)));
                dest.set(0f, 0f, pageW, pageH);
            }
            PdfDocument doc = new PdfDocument();
            try {
                PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, 1).create());
                Canvas canvas = page.getCanvas();
                canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(bmp, null, dest, paint);
                doc.finishPage(page);
                out.file = FileGateway.output(ctx, baseName + ".pdf");
                try (FileOutputStream fos = new FileOutputStream(out.file)) {
                    doc.writeTo(fos);
                    fos.flush();
                }
            } finally {
                doc.close();
            }
            if (cb != null) cb.onProgress(1f, "完成");
            return out;
        } finally {
            if (!bmp.isRecycled()) bmp.recycle();
        }
    }

    private static Bitmap rotateIfNeeded(Context ctx, Uri uri, Bitmap src) {
        int orientation = 0;
        try (InputStream in = FileGateway.open(ctx, uri)) {
            orientation = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,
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

    // ------------------------------------------------------------------ PDF → 图片

    public static ImagesOut pdfToImages(Context ctx, Uri uri, String baseName, String format,
                                        int quality, int maxEdge, Progress cb) throws Exception {
        ParcelFileDescriptor pfd = null;
        PdfRenderer renderer = null;
        ImagesOut out = new ImagesOut();
        Bitmap.CompressFormat cf;
        String ext;
        if ("JPG".equalsIgnoreCase(format)) {
            cf = Bitmap.CompressFormat.JPEG; ext = "jpg";
        } else if ("WEBP".equalsIgnoreCase(format)) {
            cf = Bitmap.CompressFormat.WEBP; ext = "webp";
        } else {
            cf = Bitmap.CompressFormat.PNG; ext = "png";
        }
        try {
            pfd = ctx.getContentResolver().openFileDescriptor(uri, "r");
            if (pfd == null) throw new Exception("打不开这个 PDF");
            renderer = new PdfRenderer(pfd);
            int total = renderer.getPageCount();
            if (total <= 0) throw new Exception("这个 PDF 里没有页面");
            int count = total;
            if (count > 200) { count = 200; out.truncated = true; }
            out.pages = count;
            for (int i = 0; i < count; i++) {
                PdfRenderer.Page page = renderer.openPage(i);
                Bitmap bmp = null;
                try {
                    int pw = page.getWidth(), ph = page.getHeight();
                    float scale = maxEdge / (float) Math.max(pw, ph);
                    int bw = Math.max(1, Math.round(pw * scale));
                    int bh = Math.max(1, Math.round(ph * scale));
                    bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                    bmp.eraseColor(Color.WHITE);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                } finally {
                    try { page.close(); } catch (Exception ignored) { }
                }
                String name = count == 1 ? baseName + "." + ext : baseName + "_p" + (i + 1) + "." + ext;
                File f = FileGateway.output(ctx, name);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    bmp.compress(cf, Math.max(1, Math.min(100, quality)), fos);
                    fos.flush();
                }
                bmp.recycle();
                out.files.add(f);
                if (cb != null) cb.onProgress((i + 1) / (float) count, "正在渲染第 " + (i + 1) + " / " + count + " 页");
            }
            return out;
        } catch (SecurityException e) {
            throw new Exception("这个 PDF 有密码保护或权限受限，解不开");
        } catch (IllegalStateException e) {
            throw new Exception("PDF 读取失败：" + e.getMessage());
        } finally {
            if (renderer != null) {
                try { renderer.close(); } catch (Exception ignored) { }
            }
            if (pfd != null) {
                try { pfd.close(); } catch (Exception ignored) { }
            }
        }
    }
}
