package com.kongzan.formatmaster.core;

import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** 表格数据转换：CSV → JSON、JSON → CSV。 */
public final class DataTool {

    public static final int TO_JSON = 0;
    public static final int TO_CSV = 1;
    private static final int LIMIT = 16 * 1024 * 1024;
    private static final int MAX_ROWS = 100000;

    private DataTool() { }

    public static final class Result {
        public File file;
        public int rows;
        public int cols;
        public boolean truncated;
    }

    public static Result run(Context ctx, Uri uri, String baseName, int target, Progress cb)
            throws Exception {
        if (cb != null) cb.onProgress(0.1f, "正在读取文件");
        String text = read(ctx, uri);
        if (cb != null) cb.onProgress(0.45f, target == TO_JSON ? "正在解析表格" : "正在解析 JSON");
        DataFormat.Out out;
        String ext;
        try {
            if (target == TO_JSON) {
                if (text.length() > 0 && text.charAt(0) == '\uFEFF') text = text.substring(1);
                if (text.trim().startsWith("[") || text.trim().startsWith("{")) {
                    throw new Exception("这个文件本身已经是 JSON 了，换个 CSV 文件吧");
                }
                out = DataFormat.csvToJson(text, MAX_ROWS);
                ext = "json";
            } else {
                out = DataFormat.jsonToCsv(text, MAX_ROWS);
                ext = "csv";
            }
        } catch (IllegalArgumentException e) {
            throw new Exception("这个 JSON 不是表格结构，转换不了");
        } catch (org.json.JSONException e) {
            throw new Exception("JSON 格式有误：" + e.getMessage());
        }
        if (cb != null) cb.onProgress(0.8f, "正在写入文件");
        Result r = new Result();
        r.rows = out.rows;
        r.cols = out.cols;
        r.truncated = out.truncated;
        r.file = FileGateway.output(ctx, baseName + "." + ext);
        try (FileOutputStream fos = new FileOutputStream(r.file)) {
            fos.write(out.text.getBytes("UTF-8"));
            fos.flush();
        }
        if (cb != null) cb.onProgress(1f, "完成");
        return r;
    }

    private static String read(Context ctx, Uri uri) throws Exception {
        InputStream in = FileGateway.open(ctx, uri);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() >= LIMIT) break;
            }
        } finally {
            try { in.close(); } catch (Exception ignored) { }
        }
        return TextIO.decode(bos.toByteArray());
    }
}
