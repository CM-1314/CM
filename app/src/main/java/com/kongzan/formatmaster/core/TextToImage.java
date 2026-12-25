package com.kongzan.formatmaster.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.util.ArrayList;
import java.util.List;

/** 纯文本 → 长图，按页切开，避免超大 bitmap。 */
public final class TextToImage {

    private static final int WIDTH = 1080;
    private static final int PADDING = 72;
    private static final int PAGE_MAX = 3600;

    private TextToImage() { }

    public static final class Result {
        public List<File> pages = new ArrayList<>();
        public int lineCount = 0;
        public boolean truncated = false;
    }

    public static Result run(Context ctx, Uri uri, String baseName, String format, int quality,
                             int style, float fontPx, Progress cb) throws Exception {
        byte[] bytes = readAll(ctx, uri, 8 * 1024 * 1024);
        return runText(ctx, decode(bytes), baseName, format, quality, style, fontPx, cb);
    }

    /** 直接排一段文字（已解码），给通用转换用。 */
    public static Result runText(Context ctx, String text, String baseName, String format, int quality,
                                 int style, float fontPx, Progress cb) throws Exception {
        Result result = new Result();
        int bg;
        int fg;
        if (style == 1) {
            bg = 0xFFF6F3EC;
            fg = 0xFF2B2620;
        } else if (style == 2) {
            bg = 0xFF111318;
            fg = 0xFFEDEFF3;
        } else {
            bg = 0xFFFFFFFF;
            fg = 0xFF1A1B1E;
        }

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(fontPx);
        paint.setColor(fg);

        float lineHeight = fontPx * 1.62f;
        float maxWidth = WIDTH - PADDING * 2f;

        List<String> lines = new ArrayList<>();
        int maxChar = 400000;
        if (text.length() > maxChar) {
            text = text.substring(0, maxChar);
            result.truncated = true;
        }
        String[] paras = text.split("\n", -1);
        for (String para : paras) {
            String s = para.replace("\r", "").replace("\t", "    ");
            if (s.length() == 0) {
                lines.add("");
                continue;
            }
            int start = 0;
            while (start < s.length()) {
                int n = paint.breakText(s, start, s.length(), true, maxWidth, null);
                if (n <= 0) n = 1;
                if (start + n < s.length()) {
                    // 尽量不在英文单词中间断
                    int space = s.lastIndexOf(' ', start + n - 1);
                    if (space > start + n / 2 && s.charAt(start + n) != ' ') n = space - start + 1;
                }
                lines.add(s.substring(start, start + n));
                start += n;
            }
        }
        result.lineCount = lines.size();

        int linesPerPage = Math.max(1, (int) ((PAGE_MAX - PADDING * 2) / lineHeight));
        int pageCount = Math.max(1, (int) Math.ceil(lines.size() / (double) linesPerPage));
        if (pageCount > 120) {
            pageCount = 120;
            result.truncated = true;
        }
        Bitmap.CompressFormat compressFormat;
        String ext;
        if ("JPG".equalsIgnoreCase(format)) {
            compressFormat = Bitmap.CompressFormat.JPEG;
            ext = "jpg";
        } else if ("WEBP".equalsIgnoreCase(format)) {
            compressFormat = Bitmap.CompressFormat.WEBP;
            ext = "webp";
        } else {
            compressFormat = Bitmap.CompressFormat.PNG;
            ext = "png";
        }

        for (int p = 0; p < pageCount; p++) {
            int from = p * linesPerPage;
            int to = Math.min(lines.size(), from + linesPerPage);
            int lineTotal = Math.max(1, to - from);
            int height = (int) Math.min(PAGE_MAX, PADDING * 2 + lineTotal * lineHeight);
            Bitmap bitmap = Bitmap.createBitmap(WIDTH, Math.max(height, PADDING * 2 + 40),
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(bg);
            float y = PADDING + fontPx;
            for (int i = from; i < to; i++) {
                String line = lines.get(i);
                if (line.length() > 0) canvas.drawText(line, PADDING, y, paint);
                y += lineHeight;
            }
            String name = pageCount == 1
                    ? baseName + "." + ext
                    : baseName + "_" + (p + 1) + "." + ext;
            File file = FileGateway.output(ctx, name);
            FileOutputStream fos = new FileOutputStream(file);
            try {
                bitmap.compress(compressFormat, Math.max(1, Math.min(100, quality)), fos);
                fos.flush();
            } finally {
                try { fos.close(); } catch (Exception ignored) { }
            }
            bitmap.recycle();
            result.pages.add(file);
            if (cb != null) {
                cb.onProgress((p + 1) / (float) pageCount, "正在排版第 " + (p + 1) + " 页");
            }
        }
        return result;
    }

    private static byte[] readAll(Context ctx, Uri uri, int limit) throws Exception {
        InputStream in = FileGateway.open(ctx, uri);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() >= limit) break;
            }
        } finally {
            try { in.close(); } catch (Exception ignored) { }
        }
        return bos.toByteArray();
    }

    private static String decode(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF) {
            return new String(bytes, 3, bytes.length - 3, Charset.forName("UTF-8"));
        }
        String text = tryDecode(bytes, "UTF-8");
        if (text != null) return text;
        text = tryDecode(bytes, "GBK");
        if (text != null) return text;
        return new String(bytes, Charset.forName("UTF-8"));
    }

    private static String tryDecode(byte[] bytes, String charsetName) {
        try {
            CharsetDecoder decoder = Charset.forName(charsetName).newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }
}
