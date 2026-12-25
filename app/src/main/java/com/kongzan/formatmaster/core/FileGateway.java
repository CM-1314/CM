package com.kongzan.formatmaster.core;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.util.Locale;

/** SAF 文件的读取、命名、尺寸。 */
public final class FileGateway {

    private FileGateway() { }

    public static String displayName(Context ctx, Uri uri) {
        String name = null;
        try (Cursor cursor = ctx.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = cursor.getString(idx);
            }
        } catch (Exception ignored) { }
        if (name == null || name.trim().length() == 0) {
            name = uri.getLastPathSegment();
        }
        if (name == null) name = "未命名文件";
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        return name;
    }

    public static long size(Context ctx, Uri uri) {
        try (Cursor cursor = ctx.getContentResolver().query(uri,
                new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) return cursor.getLong(idx);
            }
        } catch (Exception ignored) { }
        return -1L;
    }

    public static InputStream open(Context ctx, Uri uri) throws Exception {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("读不到这个文件，可能没有访问权限");
        return in;
    }

    public static File output(Context ctx, String name) {
        File dir = new File(ctx.getCacheDir(), "output");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        File f = new File(dir, name);
        if (f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        return f;
    }

    public static File workDir(Context ctx, String name) {
        File dir = new File(ctx.getExternalFilesDir(null), name);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static String prettySize(long bytes) {
        if (bytes < 0) return "大小未知";
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return new DecimalFormat("0.0").format(kb) + " KB";
        double mb = kb / 1024.0;
        if (mb < 1024) return new DecimalFormat("0.0").format(mb) + " MB";
        return new DecimalFormat("0.00").format(mb / 1024.0) + " GB";
    }

    public static String baseName(String fileName) {
        if (fileName == null) return "整理结果";
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        if (base.trim().length() == 0) base = "整理结果";
        return base;
    }

    public static String extension(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static String mimeOf(String fileName) {
        String ext = extension(fileName);
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return mime == null ? "application/octet-stream" : mime;
    }

    public static String safeName(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) {
            if ("\\/:*?\"<>|".indexOf(c) >= 0) sb.append('_');
            else sb.append(c);
        }
        String out = sb.toString().trim();
        return out.length() == 0 ? "未命名" : out;
    }
}
