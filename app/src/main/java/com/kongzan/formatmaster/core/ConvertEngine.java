package com.kongzan.formatmaster.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;

import org.json.JSONException;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 通用转换调度：任意已识别的源文件 + 目标格式 + 选项 → 一个或多个结果文件。
 * 单文件页和批量页共用这一条链路。
 */
public final class ConvertEngine {

    private static final int MAX_TABLE_ROWS = 200000;
    private static final int MAX_TEXT_BYTES = 16 * 1024 * 1024;

    private ConvertEngine() { }

    public static final class Result {
        public final List<File> files = new ArrayList<>();
        public String note = "";
        public boolean truncated;
    }

    public static Result run(Context ctx, Uri uri, String fileName, int target,
                             Formats.Options o, Progress cb) throws Exception {
        if (uri == null) throw new Exception("还没有选择文件");
        if (fileName == null) fileName = FileGateway.displayName(ctx, uri);
        int kind = Formats.detectKind(fileName);
        String ext = Formats.extOf(fileName);
        if (kind == Formats.K_UNKNOWN) throw new Exception("暂时认不出这个文件的类型");
        if (!Formats.contains(Formats.targetsFor(kind, ext), target)) {
            throw new Exception("这种文件不能转成 " + Formats.LABELS[target]);
        }
        if (o == null) o = new Formats.Options();
        final String base = FileGateway.baseName(FileGateway.safeName(fileName));
        final String T = Formats.LABELS[target];
        Result r = new Result();

        switch (kind) {
            case Formats.K_VIDEO: {
                if (target == Formats.GIF) {
                    GifTool.Out g = GifTool.run(ctx, uri, base, o.gifSecs, o.gifWidth, cb);
                    r.files.add(g.file);
                    r.note = g.width + "×" + g.height + " · " + g.frames + " 帧"
                            + (g.clipped ? " · 取前 " + o.gifSecs + " 秒" : "");
                } else {
                    String extOut = Formats.EXTS[target];
                    File out = FileGateway.output(ctx, base + "." + extOut);
                    AudioExtract.run(ctx, uri, out, T, o.kbps, cb);
                    r.files.add(out);
                    r.note = T + ("WAV".equals(T) ? " · 无损" : " · " + o.kbps + " kbps");
                }
                break;
            }
            case Formats.K_AUDIO: {
                if (target == Formats.MP4) {
                    int[] wh = ratioSize(o.ratio);
                    File out = FileGateway.output(ctx, base + ".mp4");
                    AudioToVideo.run(ctx, uri, out, wh[0], wh[1], 30, o.kbps, cb);
                    r.files.add(out);
                    r.note = "纯黑画面 · " + wh[0] + "×" + wh[1];
                } else {
                    String extOut = Formats.EXTS[target];
                    File out = FileGateway.output(ctx, base + "." + extOut);
                    AudioExtract.run(ctx, uri, out, T, o.kbps, cb);
                    r.files.add(out);
                    r.note = T + ("WAV".equals(T) ? " · 无损" : " · " + o.kbps + " kbps");
                }
                break;
            }
            case Formats.K_IMAGE: {
                if (target == Formats.PNG || target == Formats.JPG || target == Formats.WEBP) {
                    boolean lossy = target != Formats.PNG;
                    File out = FileGateway.output(ctx, base + "." + Formats.EXTS[target]);
                    ImageTool.run(ctx, uri, out, T, lossy ? o.imgQuality : 100, o.imgEdge, cb);
                    r.files.add(out);
                    r.note = T + (o.imgEdge > 0 ? " · 最长边 " + o.imgEdge + "px" : " · 保持原尺寸")
                            + (lossy ? " · 画质 " + o.imgQuality : " · 无损");
                } else if (target == Formats.BMP) {
                    if (cb != null) cb.onProgress(0.1f, "正在读取图片");
                    Bitmap bmp = ImageCodec.loadBitmap(ctx, uri, o.imgEdge);
                    try {
                        int w = bmp.getWidth(), h = bmp.getHeight();
                        int[] px = new int[w * h];
                        bmp.getPixels(px, 0, w, 0, 0, w, h);
                        byte[] bytes = ImageCodec.encodeBmp(px, w, h);
                        File out = writeBytes(ctx, base + ".bmp", bytes);
                        r.files.add(out);
                        r.note = "BMP · " + w + "×" + h + " · " + FileGateway.prettySize(bytes.length);
                    } finally {
                        bmp.recycle();
                    }
                    if (cb != null) cb.onProgress(1f, "完成");
                } else if (target == Formats.ICO) {
                    if (cb != null) cb.onProgress(0.15f, "正在裁切图标");
                    Bitmap sq = ImageCodec.loadScaled(ctx, uri, o.icoSize);
                    try {
                        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                        sq.compress(Bitmap.CompressFormat.PNG, 100, bos);
                        byte[] ico = ImageCodec.encodeIco(bos.toByteArray(), o.icoSize);
                        File out = writeBytes(ctx, base + ".ico", ico);
                        r.files.add(out);
                        r.note = "ICO · " + o.icoSize + "px · " + FileGateway.prettySize(ico.length);
                    } finally {
                        sq.recycle();
                    }
                    if (cb != null) cb.onProgress(1f, "完成");
                } else if (target == Formats.GIF) {
                    if (cb != null) cb.onProgress(0.15f, "正在读取图片");
                    Bitmap bmp = ImageCodec.loadBitmap(ctx, uri, o.gifEdge);
                    try {
                        byte[] bytes = ImageCodec.encodeStaticGif(bmp);
                        File out = writeBytes(ctx, base + ".gif", bytes);
                        r.files.add(out);
                        r.note = "GIF · " + bmp.getWidth() + "×" + bmp.getHeight()
                                + " · " + FileGateway.prettySize(bytes.length);
                    } finally {
                        bmp.recycle();
                    }
                    if (cb != null) cb.onProgress(1f, "完成");
                } else if (target == Formats.PDF) {
                    PdfTool.PdfOut po = PdfTool.imageToPdf(ctx, uri, base, o.pdfA4, cb);
                    r.files.add(po.file);
                    r.note = "PDF · " + (o.pdfA4 ? "A4 居中" : "适应图片比例");
                }
                break;
            }
            case Formats.K_PDF: {
                if (target == Formats.PNG || target == Formats.JPG || target == Formats.WEBP) {
                    PdfTool.ImagesOut io = PdfTool.pdfToImages(ctx, uri, base, T, 90, o.pdfEdge, cb);
                    r.files.addAll(io.files);
                    r.truncated = io.truncated;
                    r.note = io.pages + " 页 · " + o.pdfEdge + "px" + (io.truncated ? " · 仅前 200 页" : "");
                    if (io.pages > 1) r.note += " · 共 " + io.files.size() + " 个文件";
                }
                break;
            }
            case Formats.K_TEXT: {
                boolean[] tr = {false};
                String raw = TextIO.read(ctx, uri, MAX_TEXT_BYTES, tr);
                r.truncated = tr[0];
                String plain = DocFormat.toPlainText(ext, raw);
                if (target == Formats.TXT) {
                    File out = writeText(ctx, base + ".txt", plain);
                    r.files.add(out);
                    r.note = "纯文本 · " + countChars(plain) + " 字";
                } else if (target == Formats.HTML) {
                    File out = writeText(ctx, base + ".html", DocFormat.textToHtml(base, plain));
                    r.files.add(out);
                    r.note = "单文件网页 · " + countChars(plain) + " 字";
                } else if (target == Formats.RTF) {
                    File out = writeText(ctx, base + ".rtf", DocFormat.textToRtf(plain));
                    r.files.add(out);
                    r.note = "RTF 富文本 · " + countChars(plain) + " 字";
                } else if (target == Formats.MD) {
                    File out = writeText(ctx, base + ".md", DocFormat.textToMarkdown(base, plain));
                    r.files.add(out);
                    r.note = "Markdown · " + countChars(plain) + " 字";
                } else if (target == Formats.PDF) {
                    PdfTool.PdfOut po = PdfTool.textToPdfText(ctx, plain, base, o.pdfPt, false, cb);
                    r.files.add(po.file);
                    r.truncated = r.truncated || po.truncated;
                    r.note = "PDF · " + po.pages + " 页 · " + o.pdfPt + "pt";
                } else if (target == Formats.PNG || target == Formats.JPG || target == Formats.WEBP) {
                    TextToImage.Result ti = TextToImage.runText(ctx, plain, base, T, 92,
                            o.textStyle, o.textFont, cb);
                    r.files.addAll(ti.pages);
                    r.truncated = r.truncated || ti.truncated;
                    r.note = "文字长图 · " + (ti.pages.size() > 1 ? ti.pages.size() + " 张 · " : "")
                            + o.textFont + "px";
                }
                if (cb != null) cb.onProgress(1f, "完成");
                break;
            }
            case Formats.K_TABLE: {
                if (cb != null) cb.onProgress(0.1f, "正在读取文件");
                boolean[] tr = {false};
                String text = TextIO.read(ctx, uri, MAX_TEXT_BYTES, tr);
                DataFormat.Table t;
                try {
                    if ("json".equals(ext)) {
                        t = DataFormat.parseJson(text, MAX_TABLE_ROWS);
                    } else {
                        t = DataFormat.parseDelimited(text, MAX_TABLE_ROWS);
                    }
                } catch (JSONException e) {
                    throw new Exception("JSON 格式有误：" + e.getMessage());
                } catch (IllegalArgumentException e) {
                    throw new Exception("这个文件不是可识别的表格数据");
                }
                if (t.cols.isEmpty()) throw new Exception("这个文件里没有可用的表格数据");
                if (cb != null) cb.onProgress(0.5f, "正在生成 " + T);
                String content;
                String extOut = Formats.EXTS[target];
                switch (target) {
                    case Formats.JSON: content = DataFormat.toJson(t); break;
                    case Formats.CSV: content = DataFormat.toCsv(t, ',', true); break;
                    case Formats.TSV: content = DataFormat.toCsv(t, '\t', false); break;
                    case Formats.XML: content = DataFormat.toXml(t); break;
                    case Formats.YAML: content = DataFormat.toYaml(t); break;
                    case Formats.HTML: content = DataFormat.toHtml(t); break;
                    default: content = DataFormat.toJson(t); extOut = "json"; break;
                }
                File out = writeText(ctx, base + "." + extOut, content);
                r.files.add(out);
                r.truncated = r.truncated || t.truncated || tr[0];
                r.note = t.rows.size() + " 行 × " + t.cols.size() + " 列";
                if (cb != null) cb.onProgress(1f, "完成");
                break;
            }
            case Formats.K_ARCHIVE: {
                File out = FileGateway.output(ctx, base + "." + Formats.EXTS[target]);
                ArchiveTool.convert(ctx, uri, fileName, out, T, cb);
                r.files.add(out);
                r.note = T + " 压缩包";
                break;
            }
            default:
                throw new Exception("暂时认不出这个文件的类型");
        }
        if (r.files.isEmpty()) throw new Exception("转换没有产出文件，换个格式再试试");
        return r;
    }

    private static int[] ratioSize(int ratio) {
        if (ratio == 1) return new int[]{1280, 720};
        if (ratio == 2) return new int[]{720, 720};
        return new int[]{720, 1280};
    }

    private static int countChars(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch != '\n' && ch != '\r' && ch != ' ' && ch != '\t') n++;
        }
        return n;
    }

    private static File writeText(Context ctx, String name, String content) throws Exception {
        return writeBytes(ctx, name, content.getBytes(Charset.forName("UTF-8")));
    }

    private static File writeBytes(Context ctx, String name, byte[] bytes) throws Exception {
        File out = FileGateway.output(ctx, name);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(bytes);
            fos.flush();
        }
        return out;
    }
}
