package com.kongzan.formatmaster.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文本文档互转的纯文本逻辑：TXT / HTML / RTF / Markdown。
 * 不依赖 Android，可以直接在 JVM 上单测。
 */
public final class DocFormat {

    private DocFormat() { }

    // ------------------------------------------------------------------ 基础转义
    public static String escapeHtml(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                default: sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static String normalize(String s) {
        if (s == null) return "";
        if (s.length() > 0 && s.charAt(0) == '\uFEFF') s = s.substring(1);
        return s.replace("\r\n", "\n").replace('\r', '\n');
    }

    /** 按空行拆段。 */
    private static List<String> blocks(String text) {
        String[] parts = normalize(text).split("\n[ \\t]*\n+");
        List<String> out = new ArrayList<>();
        for (String p : parts) {
            String t = p.trim();
            if (t.length() > 0) out.add(t);
        }
        return out;
    }

    // ------------------------------------------------------------------ → HTML
    public static String textToHtml(String title, String text) {
        String t = (title == null || title.trim().isEmpty()) ? "文本文档" : title.trim();
        List<String> bs = blocks(text);
        StringBuilder body = new StringBuilder();
        for (String b : bs) {
            body.append("<p>").append(escapeHtml(b).replace("\n", "<br>\n")).append("</p>\n");
        }
        if (bs.isEmpty()) body.append("<p></p>\n");
        return "<!DOCTYPE html>\n<html lang=\"zh-CN\">\n<head>\n<meta charset=\"utf-8\">\n"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "<title>" + escapeHtml(t) + "</title>\n<style>\n"
                + "*{box-sizing:border-box}\n"
                + "body{margin:0;padding:48px 18px;background:#F3F0E8;color:#2A2721;"
                + "font-family:Georgia,'Songti SC','Noto Serif CJK SC','Source Han Serif SC',serif;}\n"
                + ".paper{max-width:760px;margin:0 auto;background:#FFFDF8;"
                + "border:1px solid #E5DFD2;border-radius:6px;padding:58px 62px 64px;"
                + "box-shadow:0 18px 48px rgba(46,38,24,.10);}\n"
                + "h1{margin:0 0 30px;font-size:28px;line-height:1.4;font-weight:700;"
                + "letter-spacing:.02em;color:#1F1C16;}\n"
                + "h1:after{content:\"\";display:block;width:46px;height:3px;margin-top:18px;"
                + "background:#2B5BD7;border-radius:2px;}\n"
                + "p{margin:0 0 1.25em;font-size:17px;line-height:1.95;letter-spacing:.01em;"
                + "text-align:justify;word-break:break-word;}\n"
                + "@media (max-width:640px){body{padding:20px 12px}.paper{padding:32px 22px 38px}"
                + "h1{font-size:23px}p{font-size:16px;line-height:1.9}}\n"
                + "@media print{body{background:#fff;padding:0}.paper{border:none;box-shadow:none;"
                + "max-width:none;padding:0}}\n"
                + "</style>\n</head>\n<body>\n<article class=\"paper\">\n"
                + "<h1>" + escapeHtml(t) + "</h1>\n" + body.toString()
                + "</article>\n</body>\n</html>\n";
    }

    // ------------------------------------------------------------------ → RTF
    public static String textToRtf(String text) {
        String s = normalize(text);
        StringBuilder sb = new StringBuilder(s.length() * 2 + 200);
        sb.append("{\\rtf1\\ansi\\ansicpg936\\deff0{\\fonttbl{\\f0\\fnil\\fcharset134 Microsoft YaHei;}}")
                .append("\\viewkind4\\uc1\\pard\\f0\\fs24\\sl360\\slmult1 ");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\n') sb.append("\\par\n");
            else if (ch == '\t') sb.append("\\tab ");
            else if (ch == '\\' || ch == '{' || ch == '}') sb.append('\\').append(ch);
            else if (ch >= 0x80) sb.append("\\u").append((int) (short) ch).append('?');
            else if (ch >= 0x20) sb.append(ch);
        }
        sb.append("}");
        return sb.toString();
    }

    // ------------------------------------------------------------------ → Markdown
    public static String textToMarkdown(String title, String text) {
        String t = (title == null || title.trim().isEmpty()) ? "文本文档" : title.trim();
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(t).append("\n\n");
        List<String> bs = blocks(text);
        for (String b : bs) {
            sb.append(b).append("\n\n");
        }
        if (bs.isEmpty()) sb.append("\n");
        return sb.toString();
    }

    // ------------------------------------------------------------------ 源格式 → 纯文本
    public static String toPlainText(String sourceExt, String text) {
        if (text == null) return "";
        String e = sourceExt == null ? "" : sourceExt.toLowerCase(Locale.ROOT);
        if (e.equals("html") || e.equals("htm") || e.equals("xml")) return stripHtml(text);
        if (e.equals("rtf")) return stripRtf(text);
        if (text.length() > 0 && text.charAt(0) == '\uFEFF') return text.substring(1);
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    public static String stripHtml(String html) {
        if (html == null) return "";
        String s = html;
        s = s.replaceAll("(?is)<(script|style|head|noscript)[^>]*>.*?</\\1\\s*>", "\n");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)<li[^>]*>", "\n• ");
        s = s.replaceAll("(?i)</?(p|div|h[1-6]|tr|li|ul|ol|blockquote|section|article|header|footer|table|pre|hr)[^>]*>", "\n");
        s = s.replaceAll("(?s)<!--.*?-->", "");
        s = s.replaceAll("<[^>]+>", "");
        s = decodeEntities(s);
        s = s.replace('\u00A0', ' ');
        s = s.replaceAll("[ \\t]+\\n", "\n");
        s = s.replaceAll("\\n[ \\t]+", "\n");
        s = s.replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }

    private static final Pattern NUM_ENTITY = Pattern.compile("&#(x?)([0-9a-fA-F]+);");

    public static String decodeEntities(String s) {
        if (s == null || s.indexOf('&') < 0) return s;
        String r = s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
                .replace("&mdash;", "—").replace("&ndash;", "–").replace("&hellip;", "…")
                .replace("&ldquo;", "“").replace("&rdquo;", "”").replace("&lsquo;", "‘")
                .replace("&rsquo;", "’").replace("&middot;", "·").replace("&copy;", "©")
                .replace("&times;", "×").replace("&divide;", "÷").replace("&yen;", "¥");
        Matcher m = NUM_ENTITY.matcher(r);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            try {
                int cp = Integer.parseInt(m.group(2), m.group(1).length() > 0 ? 16 : 10);
                if (cp <= 0 || cp > 0x10FFFF) cp = '?';
                m.appendReplacement(sb, Matcher.quoteReplacement(new String(Character.toChars(cp))));
            } catch (Exception e) {
                m.appendReplacement(sb, "");
            }
        }
        m.appendTail(sb);
        return sb.toString().replace("&amp;", "&");
    }

    /** 够用的 RTF 去格式：处理中文 \\uN?、\\par、\\tab 与转义符号。 */
    public static String stripRtf(String rtf) {
        if (rtf == null) return "";
        StringBuilder out = new StringBuilder();
        int n = rtf.length();
        int i = 0;
        // 跳过字体表 / 颜色表等带 * 的可忽略组
        while (i < n) {
            char ch = rtf.charAt(i);
            if (ch == '\\') {
                if (i + 1 >= n) break;
                char nx = rtf.charAt(i + 1);
                if (nx == '\\' || nx == '{' || nx == '}') {
                    out.append(nx);
                    i += 2;
                } else if (nx == '~') {
                    out.append('\u00A0');
                    i += 2;
                } else if (nx == '*') {
                    // 可忽略目标：跳过紧跟的一个组
                    i += 2;
                    while (i < n && rtf.charAt(i) == ' ') i++;
                    i = skipGroup(rtf, i);
                } else if (nx == '\'' && i + 3 < n) {
                    try {
                        out.append((char) Integer.parseInt(rtf.substring(i + 2, i + 4), 16));
                    } catch (Exception ignored) { }
                    i += 4;
                } else if (Character.isLetter(nx)) {
                    int j = i + 1;
                    while (j < n && Character.isLetter(rtf.charAt(j))) j++;
                    String word = rtf.substring(i + 1, j);
                    int k = j;
                    if (k < n && (rtf.charAt(k) == '-' || Character.isDigit(rtf.charAt(k)))) {
                        k++;
                        while (k < n && Character.isDigit(rtf.charAt(k))) k++;
                    }
                    String param = rtf.substring(j, k);
                    if (word.equals("par") || word.equals("line") || word.equals("sect")) out.append('\n');
                    else if (word.equals("tab")) out.append('\t');
                    else if (word.equals("u")) {
                        try {
                            int cp = Integer.parseInt(param);
                            out.append((char) (cp < 0 ? cp + 65536 : cp));
                            // 跳过替代字符 ?
                            if (k < n && rtf.charAt(k) == '?') k++;
                        } catch (Exception ignored) { }
                    } else if (word.equals("emdash")) out.append('—');
                    else if (word.equals("endash")) out.append('–');
                    else if (word.equals("bullet")) out.append('•');
                    else if (word.equals("lquote")) out.append('‘');
                    else if (word.equals("rquote")) out.append('’');
                    else if (word.equals("ldblquote")) out.append('“');
                    else if (word.equals("rdblquote")) out.append('”');
                    i = k;
                    if (i < n && rtf.charAt(i) == ' ') i++;
                } else {
                    i += 2;
                }
            } else if (ch == '{' || ch == '}') {
                i++;
            } else if (ch == '\r' || ch == '\n') {
                i++;
            } else {
                out.append(ch);
                i++;
            }
        }
        return out.toString().replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();
    }

    private static int skipGroup(String s, int i) {
        if (i >= s.length() || s.charAt(i) != '{') return i;
        int depth = 0;
        while (i < s.length()) {
            char ch = s.charAt(i);
            if (ch == '\\') { i += 2; continue; }
            if (ch == '{') depth++;
            else if (ch == '}') {
                depth--;
                if (depth == 0) return i + 1;
            }
            i++;
        }
        return i;
    }
}
