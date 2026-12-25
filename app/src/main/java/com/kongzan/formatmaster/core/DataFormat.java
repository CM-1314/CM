package com.kongzan.formatmaster.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 表格数据纯文本转换，不依赖 Android，方便单测。
 * 统一先解析成 Table 行列模型，再导出为 JSON / CSV / TSV / XML / YAML / HTML。
 */
public final class DataFormat {

    public static final class Out {
        public String text = "";
        public int rows;
        public int cols;
        public boolean truncated;
    }

    /** 行列模型：第一行是表头，其余每行一条记录。 */
    public static final class Table {
        public List<String> cols = new ArrayList<>();
        public List<String[]> rows = new ArrayList<>();
        public boolean truncated;

        public int cols() {
            return cols.size();
        }
    }

    private DataFormat() { }

    // ------------------------------------------------------------------ CSV / TSV → Table

    public static char detectDelimiter(String csv) {
        if (csv == null) return ',';
        if (csv.length() > 0 && csv.charAt(0) == '\uFEFF') csv = csv.substring(1);
        int end = csv.indexOf('\n');
        if (end < 0) end = csv.length();
        int cComma = 0, cTab = 0, cSemi = 0;
        boolean q = false;
        for (int i = 0; i < end; i++) {
            char ch = csv.charAt(i);
            if (ch == '"') q = !q;
            else if (!q) {
                if (ch == ',') cComma++;
                else if (ch == '\t') cTab++;
                else if (ch == ';') cSemi++;
            }
        }
        if (cTab > cComma && cTab >= cSemi) return '\t';
        if (cSemi > cComma && cSemi > cTab) return ';';
        return ',';
    }

    public static Table parseCsv(String text, char delim, int maxRows) {
        Table t = new Table();
        if (text == null) return t;
        if (text.length() > 0 && text.charAt(0) == '\uFEFF') text = text.substring(1);
        List<List<String>> rows = parseCsvRows(text, delim, maxRows + 2);
        if (rows.isEmpty()) return t;
        t.cols = cleanHeader(rows.get(0));
        int dataCount = rows.size() - 1;
        if (dataCount > maxRows) {
            dataCount = maxRows;
            t.truncated = true;
        }
        for (int r = 0; r < dataCount; r++) {
            List<String> row = rows.get(r + 1);
            String[] arr = new String[t.cols.size()];
            for (int c = 0; c < arr.length; c++) {
                arr[c] = c < row.size() && row.get(c) != null ? row.get(c) : "";
            }
            t.rows.add(arr);
        }
        return t;
    }

    public static Table parseDelimited(String text, int maxRows) {
        return parseCsv(text, detectDelimiter(text), maxRows);
    }

    public static Table parseJson(String json, int maxRows) throws JSONException {
        Out csv = jsonToCsv(json, maxRows);
        Table t = parseCsv(csv.text, ',', maxRows);
        t.truncated = t.truncated || csv.truncated;
        return t;
    }

    // ------------------------------------------------------------------ 导出

    public static String toJson(Table t) {
        if (t == null || t.cols.isEmpty() || t.rows.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder(Math.max(64, t.rows.size() * t.cols.size() * 24));
        sb.append("[\n");
        for (int r = 0; r < t.rows.size(); r++) {
            String[] row = t.rows.get(r);
            sb.append("  {\n");
            for (int c = 0; c < t.cols.size(); c++) {
                String v = c < row.length ? row[c] : "";
                sb.append("    \"").append(escape(t.cols.get(c))).append("\": \"")
                        .append(escape(v)).append("\"");
                sb.append(c + 1 < t.cols.size() ? ",\n" : "\n");
            }
            sb.append(r + 1 < t.rows.size() ? "  },\n" : "  }\n");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String toCsv(Table t, char delim, boolean bom) {
        StringBuilder sb = new StringBuilder();
        if (t == null || (t.cols.isEmpty() && t.rows.isEmpty())) return "";
        if (bom) sb.append('\uFEFF');
        appendLine(sb, t.cols, delim);
        for (String[] row : t.rows) appendLine(sb, row, delim);
        return sb.toString();
    }

    private static void appendLine(StringBuilder sb, List<String> cells, char delim) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(delim);
            sb.append(csvCell(cells.get(i), delim));
        }
        sb.append("\r\n");
    }

    private static void appendLine(StringBuilder sb, String[] cells, char delim) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(delim);
            sb.append(csvCell(cells[i], delim));
        }
        sb.append("\r\n");
    }

    public static String toXml(Table t) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<table columns=\"").append(t.cols.size()).append("\" rows=\"").append(t.rows.size()).append("\">\n");
        for (String[] row : t.rows) {
            sb.append("  <row>\n");
            for (int c = 0; c < t.cols.size(); c++) {
                String v = c < row.length ? row[c] : "";
                sb.append("    <col name=\"").append(xmlEscape(t.cols.get(c))).append("\">")
                        .append(xmlEscape(v)).append("</col>\n");
            }
            sb.append("  </row>\n");
        }
        sb.append("</table>\n");
        return sb.toString();
    }

    public static String toYaml(Table t) {
        if (t.cols.isEmpty() || t.rows.isEmpty()) return "[]\n";
        StringBuilder sb = new StringBuilder();
        for (String[] row : t.rows) {
            sb.append("- ").append(yamlKey(t.cols.get(0))).append(": ")
                    .append(yamlScalar(row.length > 0 ? row[0] : "")).append('\n');
            for (int c = 1; c < t.cols.size(); c++) {
                sb.append("  ").append(yamlKey(t.cols.get(c))).append(": ")
                        .append(yamlScalar(c < row.length ? row[c] : "")).append('\n');
            }
        }
        return sb.toString();
    }

    /** 尽量输出不加引号的 YAML 纯量；含特殊字符、或看起来像数字/布尔值时才加引号。 */
    private static String yamlKey(String s) {
        String k = s == null ? "" : s;
        if (k.length() == 0 || k.length() > 48 || k.indexOf(' ') >= 0 || k.indexOf(':') >= 0
                || k.indexOf('#') >= 0) return "\"" + escape(k) + "\"";
        return yamlScalar(k);
    }

    private static String yamlScalar(String s) {
        String v = s == null ? "" : s;
        if (yamlPlainOk(v)) return v;
        return "\"" + escape(v) + "\"";
    }

    private static boolean yamlPlainOk(String s) {
        if (s.length() == 0) return false;
        if (s.charAt(0) == ' ' || s.charAt(s.length() - 1) == ' ') return false;
        if ("-?:,[]{}#&*!|>'\"%@`~".indexOf(s.charAt(0)) >= 0) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < 0x20 || ch == '"' || ch == '\\' || ch == ':' || ch == '#' || ch == ','
                    || ch == '{' || ch == '}' || ch == '[' || ch == ']' || ch == '&' || ch == '*'
                    || ch == '!' || ch == '|' || ch == '>' || ch == '%' || ch == '@' || ch == '`') {
                return false;
            }
        }
        String l = s.toLowerCase(Locale.ROOT);
        if (l.equals("true") || l.equals("false") || l.equals("null") || l.equals("yes")
                || l.equals("no") || l.equals("on") || l.equals("off") || l.equals("~")) return false;
        // 看起来像数字（含负数、小数、科学计数）时加引号，避免类型被改变
        int i = 0, n = s.length();
        if (i < n && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
        int digits = 0;
        while (i < n && s.charAt(i) >= '0' && s.charAt(i) <= '9') { i++; digits++; }
        if (i < n && s.charAt(i) == '.') {
            i++;
            while (i < n && s.charAt(i) >= '0' && s.charAt(i) <= '9') { i++; digits++; }
        }
        if (digits > 0 && i == n) return false;
        return true;
    }

    public static String toHtml(Table t) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n<html lang=\"zh-CN\">\n<head>\n<meta charset=\"utf-8\">\n");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        sb.append("<title>数据表格</title>\n<style>\n");
        sb.append("body{margin:0;padding:32px 20px;background:#F6F3EC;color:#22201C;")
                .append("font-family:-apple-system,'PingFang SC','Noto Sans CJK SC','Microsoft YaHei',sans-serif;}\n");
        sb.append(".wrap{max-width:1100px;margin:0 auto;overflow-x:auto;background:#FFFEFB;")
                .append("border:1px solid #E4DED2;border-radius:14px;box-shadow:0 6px 22px rgba(40,32,20,.06);}\n");
        sb.append("table{border-collapse:collapse;width:100%;font-size:14px;}\n");
        sb.append("th,td{padding:11px 16px;text-align:left;border-bottom:1px solid #ECE7DD;white-space:nowrap;}\n");
        sb.append("th{background:#F1EDE4;font-weight:600;color:#3B372F;position:sticky;top:0;}\n");
        sb.append("tr:last-child td{border-bottom:none;} tr:nth-child(even) td{background:#FBF9F4;}\n");
        sb.append(".meta{padding:12px 16px;font-size:12px;color:#8A8377;}\n");
        sb.append("</style>\n</head>\n<body>\n<div class=\"wrap\">\n<table>\n<thead><tr>\n");
        for (String c : t.cols) sb.append("<th>").append(xmlEscape(c)).append("</th>");
        sb.append("\n</tr></thead>\n<tbody>\n");
        for (String[] row : t.rows) {
            sb.append("<tr>");
            for (int c = 0; c < t.cols.size(); c++) {
                sb.append("<td>").append(xmlEscape(c < row.length ? row[c] : "")).append("</td>");
            }
            sb.append("</tr>\n");
        }
        sb.append("</tbody>\n</table>\n<div class=\"meta\">共 ")
                .append(t.rows.size()).append(" 行 · ").append(t.cols.size()).append(" 列</div>\n</div>\n</body>\n</html>\n");
        return sb.toString();
    }

    public static String xmlEscape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default:
                    if (ch == '\t' || ch == '\n' || ch == '\r' || ch >= 0x20) sb.append(ch);
                    else sb.append(' ');
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ CSV → JSON

    public static Out csvToJson(String csv, int maxRows) {
        Out out = new Out();
        if (csv == null) csv = "";
        if (csv.length() > 0 && csv.charAt(0) == '\uFEFF') csv = csv.substring(1);
        Table t = parseCsv(csv, detectDelimiter(csv), maxRows);
        out.rows = t.rows.size();
        out.cols = t.cols.size();
        out.truncated = t.truncated;
        out.text = t.cols.isEmpty() ? "[]" : toJson(t);
        return out;
    }

    private static List<String> cleanHeader(List<String> raw) {
        List<String> out = new ArrayList<>();
        Set<String> used = new LinkedHashSet<>();
        for (int i = 0; i < raw.size(); i++) {
            String h = raw.get(i) == null ? "" : raw.get(i).trim();
            if (h.isEmpty()) h = "列" + (i + 1);
            String base = h;
            int n = 2;
            while (used.contains(h)) h = base + "_" + (n++);
            used.add(h);
            out.add(h);
        }
        return out;
    }

    private static List<List<String>> parseCsvRows(String s, char delim, int maxRows) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        int n = s.length();
        for (int i = 0; i <= n; i++) {
            char ch = i < n ? s.charAt(i) : '\n';
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < n && s.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else if (i == n) {
                    inQuotes = false;
                    row.add(cell.toString());
                    cell.setLength(0);
                } else {
                    cell.append(ch);
                }
                continue;
            }
            if (ch == '"' && cell.length() == 0) {
                inQuotes = true;
            } else if (ch == delim) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (ch == '\r') {
                // skip, handled by \n
            } else if (ch == '\n') {
                row.add(cell.toString());
                cell.setLength(0);
                if (!(row.size() == 1 && row.get(0).isEmpty())) {
                    rows.add(row);
                    if (rows.size() >= maxRows + 1) return rows;
                }
                row = new ArrayList<>();
            } else {
                cell.append(ch);
            }
        }
        return rows;
    }

    private static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
                    else sb.append(ch);
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ JSON → CSV

    public static Out jsonToCsv(String json, int maxRows) throws JSONException {
        Out out = new Out();
        if (json == null) json = "";
        if (json.length() > 0 && json.charAt(0) == '\uFEFF') json = json.substring(1);
        Object root = new JSONTokener(json).nextValue();
        if (root instanceof JSONObject) {
            JSONObject o = (JSONObject) root;
            JSONArray arr = null;
            // 常见包装：{"data": [...]} / {"list": [...]}
            String[] candidates = {"data", "list", "items", "rows", "records", "result"};
            for (String k : candidates) {
                Object v = o.opt(k);
                if (v instanceof JSONArray) { arr = (JSONArray) v; break; }
            }
            if (arr == null && o.length() == 1) {
                Object v = o.opt(o.keys().next());
                if (v instanceof JSONArray) arr = (JSONArray) v;
            }
            if (arr != null) root = arr;
            else {
                JSONArray wrap = new JSONArray();
                wrap.put(o);
                root = wrap;
            }
        }
        if (!(root instanceof JSONArray)) {
            throw new IllegalArgumentException("需要 JSON 数组或对象");
        }
        JSONArray arr = (JSONArray) root;
        int n = arr.length();
        boolean truncated = n > maxRows;
        if (truncated) n = maxRows;

        if (n == 0) {
            out.text = "\uFEFF";
            return out;
        }
        Object first = arr.opt(0);
        StringBuilder sb = new StringBuilder(n * 64);
        sb.append('\uFEFF');
        if (first instanceof JSONObject) {
            // keySet 顺序不保证插入序（org.json 用 HashMap），按首次出现的 key 排序修正
            List<String> ordered = orderKeys(arr, n);
            Set<String> keys = new LinkedHashSet<>(ordered);
            out.cols = keys.size();
            out.rows = n;
            StringBuilder line = new StringBuilder();
            boolean firstCol = true;
            for (String k : keys) {
                if (!firstCol) line.append(',');
                line.append(csvCell(k));
                firstCol = false;
            }
            sb.append(line).append("\r\n");
            for (int i = 0; i < n; i++) {
                Object o = arr.opt(i);
                JSONObject jo = o instanceof JSONObject ? (JSONObject) o : new JSONObject();
                line.setLength(0);
                firstCol = true;
                for (String k : keys) {
                    if (!firstCol) line.append(',');
                    line.append(csvCell(valueText(jo.opt(k))));
                    firstCol = false;
                }
                sb.append(line).append("\r\n");
            }
        } else if (first instanceof JSONArray) {
            int cols = 0;
            for (int i = 0; i < n; i++) {
                Object o = arr.opt(i);
                if (o instanceof JSONArray) cols = Math.max(cols, ((JSONArray) o).length());
            }
            out.cols = cols;
            out.rows = n;
            for (int i = 0; i < n; i++) {
                Object o = arr.opt(i);
                JSONArray row = o instanceof JSONArray ? (JSONArray) o : new JSONArray();
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < cols; c++) {
                    if (c > 0) line.append(',');
                    line.append(csvCell(valueText(row.opt(c))));
                }
                sb.append(line).append("\r\n");
            }
        } else {
            out.cols = 1;
            out.rows = n;
            sb.append("value\r\n");
            for (int i = 0; i < n; i++) {
                sb.append(csvCell(valueText(arr.opt(i)))).append("\r\n");
            }
        }
        out.truncated = truncated;
        out.text = sb.toString();
        return out;
    }

    private static List<String> orderKeys(JSONArray arr, int n) {
        LinkedHashSet<String> keys = new LinkedHashSet<>();
        for (int i = 0; i < n; i++) {
            Object o = arr.opt(i);
            if (!(o instanceof JSONObject)) continue;
            JSONObject jo = (JSONObject) o;
            final String src = o.toString();
            List<String> ks = new ArrayList<>();
            java.util.Iterator<String> it = jo.keys();
            while (it.hasNext()) ks.add(it.next());
            java.util.Collections.sort(ks, new java.util.Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    int pa = src.indexOf(JSONObject.quote(a));
                    int pb = src.indexOf(JSONObject.quote(b));
                    if (pa < 0) pa = Integer.MAX_VALUE;
                    if (pb < 0) pb = Integer.MAX_VALUE;
                    if (pa != pb) return pa < pb ? -1 : 1;
                    return a.compareTo(b);
                }
            });
            keys.addAll(ks);
        }
        return new ArrayList<>(keys);
    }

    private static String valueText(Object v) {
        if (v == null || v == JSONObject.NULL) return "";
        if (v instanceof String) return (String) v;
        if (v instanceof Number || v instanceof Boolean) return String.valueOf(v);
        return v.toString();
    }

    private static String csvCell(String v) {
        return csvCell(v, ',');
    }

    private static String csvCell(String v, char delim) {
        if (v == null || v.isEmpty()) return "";
        boolean needQuote = false;
        int len = v.length();
        for (int i = 0; i < len; i++) {
            char ch = v.charAt(i);
            if (ch == delim || ch == ',' || ch == '"' || ch == '\n' || ch == '\r' || ch == '\t') {
                needQuote = true;
                break;
            }
        }
        if (!needQuote && (v.charAt(0) == ' ' || v.charAt(len - 1) == ' ')) needQuote = true;
        if (!needQuote) return v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
