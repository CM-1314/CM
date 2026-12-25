package com.kongzan.formatmaster;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** 轻量本地设置：深色模式 + 功能排序。 */
final class Prefs {

    private static final String NAME = "format_master_prefs";
    private static final String KEY_DARK = "dark_mode";
    private static final String KEY_ORDER = "tool_order";

    private Prefs() { }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static boolean isDark(Context c) {
        return sp(c).getBoolean(KEY_DARK, false);
    }

    static void setDark(Context c, boolean dark) {
        sp(c).edit().putBoolean(KEY_DARK, dark).apply();
    }

    /** 读取保存的顺序；无效或不全时用默认顺序补齐。 */
    static List<Integer> loadOrder(Context c, int count) {
        List<Integer> out = new ArrayList<>();
        String raw = sp(c).getString(KEY_ORDER, "");
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split(",");
            for (String p : parts) {
                try {
                    int v = Integer.parseInt(p.trim());
                    if (v >= 0 && v < count && !out.contains(v)) out.add(v);
                } catch (NumberFormatException ignored) { }
            }
        }
        for (int i = 0; i < count; i++) if (!out.contains(i)) out.add(i);
        return out;
    }

    static void saveOrder(Context c, List<Integer> order) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(order.get(i));
        }
        sp(c).edit().putString(KEY_ORDER, sb.toString()).apply();
    }
}
