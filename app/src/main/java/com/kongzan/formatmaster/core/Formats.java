package com.kongzan.formatmaster.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 格式目录：可识别的源类型、23 种目标格式、适用关系、描述与可调选项。
 * 纯 Java，不依赖 Android，方便在 JVM 上单测。
 */
public final class Formats {

    // ------------------------------------------------------------------ 源类型
    public static final int K_VIDEO = 0;
    public static final int K_AUDIO = 1;
    public static final int K_IMAGE = 2;
    public static final int K_PDF = 3;
    public static final int K_TEXT = 4;
    public static final int K_TABLE = 5;
    public static final int K_ARCHIVE = 6;
    public static final int K_UNKNOWN = 7;

    public static final String[] KIND_NAMES = {
            "视频", "音频", "图片", "PDF 文档", "文本文档", "表格数据", "压缩包", "未知格式"};

    // ------------------------------------------------------------------ 目标格式
    public static final int MP3 = 0;
    public static final int M4A = 1;
    public static final int WAV = 2;
    public static final int MP4 = 3;
    public static final int GIF = 4;
    public static final int PNG = 5;
    public static final int JPG = 6;
    public static final int WEBP = 7;
    public static final int BMP = 8;
    public static final int ICO = 9;
    public static final int PDF = 10;
    public static final int TXT = 11;
    public static final int HTML = 12;
    public static final int RTF = 13;
    public static final int MD = 14;
    public static final int JSON = 15;
    public static final int CSV = 16;
    public static final int TSV = 17;
    public static final int XML = 18;
    public static final int YAML = 19;
    public static final int ZIP = 20;
    public static final int TAR = 21;
    public static final int TARGZ = 22;
    public static final int COUNT = 23;

    public static final String[] LABELS = {
            "MP3", "M4A", "WAV", "MP4", "GIF", "PNG", "JPG", "WEBP", "BMP", "ICO", "PDF",
            "TXT", "HTML", "RTF", "MD", "JSON", "CSV", "TSV", "XML", "YAML", "ZIP", "TAR", "TAR.GZ"};

    public static final String[] EXTS = {
            "mp3", "m4a", "wav", "mp4", "gif", "png", "jpg", "webp", "bmp", "ico", "pdf",
            "txt", "html", "rtf", "md", "json", "csv", "tsv", "xml", "yaml", "zip", "tar", "tar.gz"};

    /** 每组格式在界面上的归属字：音频 / 图片 / 文档 / 数据 / 压缩包 … */
    public static final String[] TAGS = {
            "音频", "音频", "音频", "视频", "动图", "图片", "图片", "图片", "图片", "图标", "文档",
            "文本", "网页", "文档", "文档", "数据", "数据", "数据", "数据", "数据", "压缩包", "压缩包", "压缩包"};

    private static final Set<String> VIDEO = set("mp4", "mov", "mkv", "webm", "avi", "3gp", "flv",
            "m4v", "ts", "wmv", "mts", "m2ts");
    private static final Set<String> AUDIO = set("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus",
            "amr", "wma");
    private static final Set<String> IMAGE = set("png", "jpg", "jpeg", "webp", "bmp", "gif", "heic",
            "heif", "tif", "tiff", "avif");
    private static final Set<String> TABLE = set("csv", "tsv", "json");
    private static final Set<String> TEXT = set("txt", "text", "md", "markdown", "html", "htm", "xml",
            "rtf", "log", "ini", "cfg", "conf", "yaml", "yml", "srt");
    private static final Set<String> ARCHIVE = set("zip", "tar", "gz", "tgz", "tar.gz");

    private static final int[] T_VIDEO = {MP3, M4A, WAV, GIF};
    private static final int[] T_AUDIO = {MP3, M4A, WAV, MP4};
    private static final int[] T_IMAGE = {PNG, JPG, WEBP, BMP, ICO, GIF, PDF};
    private static final int[] T_PDF = {PNG, JPG, WEBP};
    private static final int[] T_TEXT = {TXT, PDF, PNG, JPG, WEBP, HTML, RTF, MD};
    private static final int[] T_TABLE = {JSON, CSV, TSV, XML, YAML, HTML};
    private static final int[] T_ARCHIVE = {ZIP, TAR, TARGZ};

    private Formats() { }

    private static Set<String> set(String... v) {
        return new HashSet<>(Arrays.asList(v));
    }

    public static String extOf(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return "";
        String e = fileName.substring(dot + 1).toLowerCase(Locale.ROOT).trim();
        if (e.equals("tgz")) return "tar.gz";
        if (e.equals("jpeg")) return "jpg";
        if (e.equals("markdown")) return "md";
        if (e.equals("htm")) return "html";
        if (e.equals("yml")) return "yaml";
        return e;
    }

    /** 按文件名后缀识别源类型。 */
    public static int detectKind(String fileName) {
        String e = extOf(fileName);
        if (e.length() == 0) return K_UNKNOWN;
        if (VIDEO.contains(e)) return K_VIDEO;
        if (AUDIO.contains(e)) return K_AUDIO;
        if (IMAGE.contains(e)) return K_IMAGE;
        if (e.equals("pdf")) return K_PDF;
        if (TABLE.contains(e)) return K_TABLE;
        if (TEXT.contains(e)) return K_TEXT;
        if (ARCHIVE.contains(e)) return K_ARCHIVE;
        return K_UNKNOWN;
    }

    /** 某种源类型可以转成哪些目标格式（自动去掉和源相同的格式）。 */
    public static int[] targetsFor(int kind, String sourceExt) {
        int[] all;
        switch (kind) {
            case K_VIDEO: all = T_VIDEO; break;
            case K_AUDIO: all = T_AUDIO; break;
            case K_IMAGE: all = T_IMAGE; break;
            case K_PDF: all = T_PDF; break;
            case K_TEXT: all = T_TEXT; break;
            case K_TABLE: all = T_TABLE; break;
            case K_ARCHIVE: all = T_ARCHIVE; break;
            default: return new int[0];
        }
        String e = sourceExt == null ? "" : sourceExt.toLowerCase(Locale.ROOT);
        if (e.equals("jpeg")) e = "jpg";
        if (e.equals("tgz")) e = "tar.gz";
        ArrayList<Integer> list = new ArrayList<>();
        for (int t : all) {
            if (!EXTS[t].equals(e)) list.add(t);
        }
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i);
        return out;
    }

    public static int defaultTarget(int kind, String sourceExt) {
        int[] t = targetsFor(kind, sourceExt);
        return t.length == 0 ? -1 : t[0];
    }

    public static boolean contains(int[] arr, int v) {
        if (arr == null) return false;
        for (int a : arr) if (a == v) return true;
        return false;
    }

    // ------------------------------------------------------------------ 描述
    public static String describe(int kind, int target) {
        if (kind == K_VIDEO) {
            switch (target) {
                case MP3: return "提取音轨并编码为 MP3，码率可选";
                case M4A: return "提取音轨打包为 M4A；源音轨本身是 AAC 时直接保留，不二次压缩";
                case WAV: return "提取为无损 WAV（PCM），体积较大";
                case GIF: return "按时间抽帧，合成循环播放的 GIF 动图";
            }
        } else if (kind == K_AUDIO) {
            switch (target) {
                case MP3: return "解码后重新编码为 MP3，码率可选";
                case M4A: return "转为 M4A（AAC）；源本身是 AAC 时直接无损搬家";
                case WAV: return "解码为无损 WAV（PCM）";
                case MP4: return "给音频配上一块纯黑画面，输出可直接播放的 MP4 视频";
            }
        } else if (kind == K_IMAGE) {
            switch (target) {
                case PNG: return "无损 PNG，保留透明通道";
                case JPG: return "有损 JPG，照片首选，透明区域自动填白";
                case WEBP: return "体积更小的 WebP，兼容主流浏览器与相册";
                case BMP: return "未压缩 BMP 位图，老软件兼容性好";
                case ICO: return "打包成应用图标 .ico，最大 256 px";
                case GIF: return "生成单帧静态 GIF";
                case PDF: return "生成单页 PDF 文档";
            }
        } else if (kind == K_PDF) {
            switch (target) {
                case PNG: return "把每一页渲染成 PNG 图片，白底高清";
                case JPG: return "把每一页渲染成 JPG 图片，体积更小";
                case WEBP: return "把每一页渲染成 WebP 图片";
            }
        } else if (kind == K_TEXT) {
            switch (target) {
                case TXT: return "纯文本，UTF-8 编码";
                case PDF: return "按 A4 排版成多页 PDF";
                case PNG: return "把整段文字排成一张高清长图（PNG）";
                case JPG: return "把整段文字排成一张高清长图（JPG）";
                case WEBP: return "把整段文字排成一张长图（WebP），体积更小";
                case HTML: return "带排版的单文件网页，双击即可打开";
                case RTF: return "Word / WPS 可直接打开的富文本";
                case MD: return "整理成 Markdown 段落格式";
            }
        } else if (kind == K_TABLE) {
            switch (target) {
                case JSON: return "转成对象数组 JSON，每行一个对象";
                case CSV: return "逗号分隔，带 BOM，Excel 打开不乱码";
                case TSV: return "制表符分隔，方便粘贴进表格";
                case XML: return "每行一个 <row> 的结构化 XML";
                case YAML: return "列表 + 映射结构，字段名用双引号";
                case HTML: return "带样式的单文件网页表格";
            }
        } else if (kind == K_ARCHIVE) {
            switch (target) {
                case ZIP: return "重新打包为标准 ZIP 压缩包";
                case TAR: return "未压缩的 tar 归档";
                case TARGZ: return "gzip 压缩的 tar 归档（.tar.gz）";
            }
        }
        if (target == GIF) return "生成 GIF 动图";
        return "转换后以 " + LABELS[target] + " 格式保存";
    }

    // ------------------------------------------------------------------ 可调选项
    public static final class Options {
        public int kbps = 192;
        public int ratio = 0;        // 0 竖屏 1 横屏 2 方形
        public int gifSecs = 10;
        public int gifWidth = 320;
        public int imgEdge = 2000;   // 0 = 保持原尺寸
        public int imgQuality = 90;
        public int gifEdge = 720;
        public int icoSize = 256;
        public int textStyle = 0;    // 0 纸白 1 暖米 2 夜墨
        public int textFont = 32;
        public int pdfPt = 12;
        public boolean pdfA4 = false;
        public int pdfEdge = 2000;
    }

    public static final class OptGroup {
        public String title;
        public String[] labels;
        public int selected;
        public int key;

        public OptGroup(String title, String[] labels, int selected, int key) {
            this.title = title;
            this.labels = labels;
            this.selected = selected;
            this.key = key;
        }
    }

    public static final int KEY_KBPS = 1;
    public static final int KEY_RATIO = 2;
    public static final int KEY_GIF_SECS = 3;
    public static final int KEY_GIF_WIDTH = 4;
    public static final int KEY_IMG_EDGE = 5;
    public static final int KEY_IMG_QUALITY = 6;
    public static final int KEY_GIF_EDGE = 7;
    public static final int KEY_ICO_SIZE = 8;
    public static final int KEY_TEXT_STYLE = 9;
    public static final int KEY_TEXT_FONT = 10;
    public static final int KEY_PDF_PT = 11;
    public static final int KEY_PDF_A4 = 12;
    public static final int KEY_PDF_EDGE = 13;

    private static int idx(int value, int[] table) {
        for (int i = 0; i < table.length; i++) if (table[i] == value) return i;
        return 0;
    }

    /** 当前 (源类型, 目标格式) 下需要展示的选项组。 */
    public static ArrayList<OptGroup> optionGroups(int kind, int target, Options o) {
        ArrayList<OptGroup> g = new ArrayList<>();
        if ((kind == K_VIDEO || kind == K_AUDIO) && (target == MP3 || target == M4A)) {
            g.add(new OptGroup("码率", new String[]{"128 kbps", "192 kbps", "320 kbps"},
                    idx(o.kbps, new int[]{128, 192, 320}), KEY_KBPS));
        }
        if (kind == K_AUDIO && target == MP4) {
            g.add(new OptGroup("画面", new String[]{"竖屏 9:16", "横屏 16:9", "方形 1:1"},
                    Math.max(0, Math.min(2, o.ratio)), KEY_RATIO));
        }
        if (kind == K_VIDEO && target == GIF) {
            g.add(new OptGroup("截取时长", new String[]{"5 秒", "10 秒", "15 秒"},
                    idx(o.gifSecs, new int[]{5, 10, 15}), KEY_GIF_SECS));
            g.add(new OptGroup("宽度", new String[]{"240 px", "320 px", "400 px"},
                    idx(o.gifWidth, new int[]{240, 320, 400}), KEY_GIF_WIDTH));
        }
        if (kind == K_IMAGE && (target == PNG || target == JPG || target == WEBP || target == BMP)) {
            g.add(new OptGroup("分辨率", new String[]{"高清 2000px", "标准 1600px", "保持原尺寸"},
                    idx(o.imgEdge, new int[]{2000, 1600, 0}), KEY_IMG_EDGE));
        }
        if (kind == K_IMAGE && (target == JPG || target == WEBP)) {
            g.add(new OptGroup("画质", new String[]{"标准 80", "高清 90", "极致 96"},
                    idx(o.imgQuality, new int[]{80, 90, 96}), KEY_IMG_QUALITY));
        }
        if (kind == K_IMAGE && target == ICO) {
            g.add(new OptGroup("图标尺寸", new String[]{"256 px", "128 px", "64 px"},
                    idx(o.icoSize, new int[]{256, 128, 64}), KEY_ICO_SIZE));
        }
        if (kind == K_IMAGE && target == GIF) {
            g.add(new OptGroup("画面宽度", new String[]{"480 px", "720 px", "1080 px"},
                    idx(o.gifEdge, new int[]{480, 720, 1080}), KEY_GIF_EDGE));
        }
        if (kind == K_IMAGE && target == PDF) {
            g.add(new OptGroup("页面", new String[]{"适应图片比例", "A4 纸张居中"},
                    o.pdfA4 ? 1 : 0, KEY_PDF_A4));
        }
        if (kind == K_TEXT && (target == PNG || target == JPG || target == WEBP)) {
            g.add(new OptGroup("字号", new String[]{"小 26px", "中 32px", "大 40px"},
                    idx(o.textFont, new int[]{26, 32, 40}), KEY_TEXT_FONT));
            g.add(new OptGroup("底色", new String[]{"纸白", "暖米", "夜墨"},
                    Math.max(0, Math.min(2, o.textStyle)), KEY_TEXT_STYLE));
        }
        if (kind == K_TEXT && target == PDF) {
            g.add(new OptGroup("正文字号", new String[]{"小 10 pt", "中 12 pt", "大 15 pt"},
                    idx(o.pdfPt, new int[]{10, 12, 15}), KEY_PDF_PT));
        }
        if (kind == K_PDF && (target == PNG || target == JPG || target == WEBP)) {
            g.add(new OptGroup("清晰度", new String[]{"标准 1400px", "高清 2000px", "超清 3000px"},
                    idx(o.pdfEdge, new int[]{1400, 2000, 3000}), KEY_PDF_EDGE));
        }
        return g;
    }

    public static void setOption(Options o, int key, int index) {
        switch (key) {
            case KEY_KBPS: o.kbps = new int[]{128, 192, 320}[Math.max(0, Math.min(2, index))]; break;
            case KEY_RATIO: o.ratio = Math.max(0, Math.min(2, index)); break;
            case KEY_GIF_SECS: o.gifSecs = new int[]{5, 10, 15}[Math.max(0, Math.min(2, index))]; break;
            case KEY_GIF_WIDTH: o.gifWidth = new int[]{240, 320, 400}[Math.max(0, Math.min(2, index))]; break;
            case KEY_IMG_EDGE: o.imgEdge = new int[]{2000, 1600, 0}[Math.max(0, Math.min(2, index))]; break;
            case KEY_IMG_QUALITY: o.imgQuality = new int[]{80, 90, 96}[Math.max(0, Math.min(2, index))]; break;
            case KEY_GIF_EDGE: o.gifEdge = new int[]{480, 720, 1080}[Math.max(0, Math.min(2, index))]; break;
            case KEY_ICO_SIZE: o.icoSize = new int[]{256, 128, 64}[Math.max(0, Math.min(2, index))]; break;
            case KEY_TEXT_STYLE: o.textStyle = Math.max(0, Math.min(2, index)); break;
            case KEY_TEXT_FONT: o.textFont = new int[]{26, 32, 40}[Math.max(0, Math.min(2, index))]; break;
            case KEY_PDF_PT: o.pdfPt = new int[]{10, 12, 15}[Math.max(0, Math.min(2, index))]; break;
            case KEY_PDF_A4: o.pdfA4 = index == 1; break;
            case KEY_PDF_EDGE: o.pdfEdge = new int[]{1400, 2000, 3000}[Math.max(0, Math.min(2, index))]; break;
            default: break;
        }
    }
}
