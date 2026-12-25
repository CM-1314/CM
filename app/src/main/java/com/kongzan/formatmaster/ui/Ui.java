package com.kongzan.formatmaster.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 视觉基调：中性纸感底色 + 墨色文字 + 低饱和的分组点缀色，强调色取自图标的钴蓝。
 * 支持运行时切换 浅色 / 深色（字段是动态的，所有界面每次重建时读取最新值）。
 * 文件名沿用 v1.1.0，外部只通过静态字段与方法访问。
 */
public final class Ui {

    public static boolean dark = false;

    // 动态色板
    public static int BG;
    public static int CARD;
    public static int CARD_LINE;
    public static int INK;
    public static int INK2;
    public static int INK3;
    public static int LINE;
    public static int TINT;
    public static int SOFT;
    public static int NAV;
    public static int ACCENT;
    public static int ACCENT_DEEP;
    public static int ACCENT_SOFT;
    public static int ON_ACCENT;
    public static int TEAL;
    public static int TEAL_SOFT;
    public static int AMBER;
    public static int AMBER_SOFT;
    public static int VIOLET;
    public static int VIOLET_SOFT;
    public static int GREEN;
    public static int GREEN_SOFT;
    public static int ERROR;

    static {
        apply(false);
    }

    private Ui() { }

    /** 切换整套色板。 */
    public static void apply(boolean darkMode) {
        dark = darkMode;
        if (!darkMode) {
            BG = 0xFFF3F0E8;
            CARD = 0xFFFFFEFB;
            CARD_LINE = 0xFFE6E0D4;
            INK = 0xFF1B1D22;
            INK2 = 0xFF5C626C;
            INK3 = 0xFF989CA4;
            LINE = 0xFFE4DFD4;
            TINT = 0xFFEDE9E0;
            SOFT = 0xFFF7F4ED;
            NAV = 0xFFFFFEFB;
            ACCENT = 0xFF2555C8;
            ACCENT_DEEP = 0xFF163C98;
            ACCENT_SOFT = 0xFFE3EAFB;
            ON_ACCENT = 0xFFFFFFFF;
            TEAL = 0xFF0A7C8D;
            TEAL_SOFT = 0xFFDCEEF0;
            AMBER = 0xFFA8631C;
            AMBER_SOFT = 0xFFF7E9D6;
            VIOLET = 0xFF574B9E;
            VIOLET_SOFT = 0xFFE8E5F5;
            GREEN = 0xFF2E7354;
            GREEN_SOFT = 0xFFDDEDE4;
            ERROR = 0xFFB23A30;
        } else {
            BG = 0xFF0F1114;
            CARD = 0xFF181B20;
            CARD_LINE = 0xFF272B33;
            INK = 0xFFF1EFEA;
            INK2 = 0xFFA4AAB3;
            INK3 = 0xFF6F757E;
            LINE = 0xFF272B33;
            TINT = 0xFF1F232A;
            SOFT = 0xFF1D2127;
            NAV = 0xFF14171B;
            ACCENT = 0xFF4D76E8;
            ACCENT_DEEP = 0xFF3A5FC8;
            ACCENT_SOFT = 0xFF1B2846;
            ON_ACCENT = 0xFFFFFFFF;
            TEAL = 0xFF3BA3B4;
            TEAL_SOFT = 0xFF14303A;
            AMBER = 0xFFD2924A;
            AMBER_SOFT = 0xFF33291B;
            VIOLET = 0xFF9C8FE8;
            VIOLET_SOFT = 0xFF272544;
            GREEN = 0xFF58AD87;
            GREEN_SOFT = 0xFF173026;
            ERROR = 0xFFE07A70;
        }
    }

    public static int[] accents() {
        return new int[]{ACCENT, TEAL, AMBER, VIOLET, GREEN};
    }

    public static int[] softs() {
        return new int[]{ACCENT_SOFT, TEAL_SOFT, AMBER_SOFT, VIOLET_SOFT, GREEN_SOFT};
    }

    // ------------------------------------------------------------------ 尺寸

    public static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static int dpI(Context c, float v) {
        return Math.round(dp(c, v));
    }

    public static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics());
    }

    // ------------------------------------------------------------------ 颜色

    /** 线性混色：t=0 返回 a，t=1 返回 b。 */
    public static int blend(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (int) (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t);
        int rr = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int gg = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bb = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.argb(aa, rr, gg, bb);
    }

    public static int alpha(int color, float a) {
        int al = Math.round(255 * Math.max(0f, Math.min(1f, a)));
        return (color & 0x00FFFFFF) | (al << 24);
    }

    // ------------------------------------------------------------------ 文字

    /** weight: 0 常规 1 中等 2 加粗。 */
    public static TextView text(Context c, CharSequence s, float sizeSp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (weight == 1) {
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        } else if (weight == 2) {
            t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        } else {
            t.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        t.setIncludeFontPadding(false);
        return t;
    }

    /** 衬线标题字（中文落在系统宋体 / Noto Serif）。 */
    public static TextView serif(Context c, CharSequence s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    /** 等宽数字 / 编号。 */
    public static TextView mono(Context c, CharSequence s, float sizeSp, int color) {
        TextView t = text(c, s, sizeSp, color, 1);
        t.setTypeface(Typeface.create("monospace", Typeface.NORMAL));
        return t;
    }

    public static TextView label(Context c, String s, int color) {
        TextView t = text(c, s, 10f, color, 1);
        t.setLetterSpacing(0.2f);
        return t;
    }

    // ------------------------------------------------------------------ 背景

    public static GradientDrawable round(Context c, int fill, float radiusDp) {
        return roundPx(fill, dp(c, radiusDp));
    }

    public static GradientDrawable roundPx(int fill, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static GradientDrawable roundStroke(Context c, int fill, float radiusDp, int stroke, float strokeDp) {
        GradientDrawable g = round(c, fill, radiusDp);
        g.setStroke(Math.max(1, dpI(c, strokeDp)), stroke);
        return g;
    }

    public static GradientDrawable cardBg(Context c) {
        return roundStroke(c, CARD, 20, CARD_LINE, 1);
    }

    /** 平铺卡片（细边、无阴影、纸感）。 */
    public static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(cardBg(c));
        return l;
    }

    /** 可点击卡片，带主题色水波纹。 */
    public static LinearLayout clickableCard(Context c, int accent, int radiusDp) {
        LinearLayout l = column(c);
        float r = dp(c, radiusDp);
        GradientDrawable body = roundStroke(c, CARD, radiusDp, CARD_LINE, 1f);
        GradientDrawable mask = roundPx(0xFFFFFFFF, r);
        l.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(accent, 0.14f)), body, mask));
        l.setClickable(true);
        l.setFocusable(true);
        return l;
    }

    /** 给任意 View 套一层圆角底 + 水波纹，并强制圆角裁剪子视图。 */
    public static void pressable(View v, GradientDrawable body, int rippleColor, float radiusPx) {
        GradientDrawable mask = roundPx(0xFFFFFFFF, radiusPx);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), body, mask));
        v.setClickable(true);
        v.setFocusable(true);
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View space(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dpI(c, dp)));
        return v;
    }

    public static View hspace(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dpI(c, dp), 1));
        return v;
    }

    public static View hairline(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpI(c, 0.7f))));
        return v;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpW(int w) {
        return new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams lpMatch() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams lpWeight(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    public static ViewGroup.MarginLayoutParams margins(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        ViewGroup.MarginLayoutParams m;
        if (p instanceof ViewGroup.MarginLayoutParams) {
            m = (ViewGroup.MarginLayoutParams) p;
        } else if (p instanceof LinearLayout.LayoutParams) {
            m = new LinearLayout.LayoutParams(p);
        } else {
            m = new LinearLayout.LayoutParams(p == null
                    ? ViewGroup.LayoutParams.MATCH_PARENT : p.width,
                    p == null ? ViewGroup.LayoutParams.WRAP_CONTENT : p.height);
        }
        m.setMargins(l, t, r, b);
        v.setLayoutParams(m);
        return m;
    }

    // ------------------------------------------------------------------ 组件样式

    /** 小节标题：左边一小段色条 + 中文标题 + 英文小字。返回整行。 */
    public static LinearLayout sectionHead(Context c, String zh, String en, int accent) {
        LinearLayout r = row(c);
        View bar = new View(c);
        bar.setBackground(round(c, accent, 2));
        r.addView(bar, new LinearLayout.LayoutParams(dpI(c, 4), dpI(c, 15)));
        TextView t = serif(c, zh, 17f, INK, true);
        LinearLayout.LayoutParams tp = lpW(ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.leftMargin = dpI(c, 9);
        r.addView(t, tp);
        if (en != null && en.length() > 0) {
            TextView e = mono(c, en, 9.5f, INK3);
            e.setLetterSpacing(0.14f);
            LinearLayout.LayoutParams ep = lpW(ViewGroup.LayoutParams.WRAP_CONTENT);
            ep.leftMargin = dpI(c, 9);
            r.addView(e, ep);
        }
        return r;
    }

    /** 圆形 / 圆角方块的图标底板。 */
    public static android.widget.FrameLayout iconTile(Context c, int accent, int soft, float sizeDp, float radiusDp,
                                                       int iconType, float iconDp) {
        return iconTile(c, accent, soft, sizeDp, radiusDp, iconType, iconDp, null);
    }

    public static android.widget.FrameLayout iconTile(Context c, int accent, int soft, float sizeDp, float radiusDp,
                                                       int iconType, float iconDp, Integer fillOverride) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        f.setBackground(round(c, fillOverride == null ? soft : fillOverride, radiusDp));
        IconView ic = new IconView(c, iconType);
        ic.setColor(accent);
        android.widget.FrameLayout.LayoutParams p = new android.widget.FrameLayout.LayoutParams(
                dpI(c, iconDp), dpI(c, iconDp));
        p.gravity = Gravity.CENTER;
        f.addView(ic, p);
        f.setLayoutParams(new LinearLayout.LayoutParams(dpI(c, sizeDp), dpI(c, sizeDp)));
        return f;
    }

    /** 图片图标（带圆角裁剪）。 */
    public static android.widget.ImageView appIcon(Context c, int resId, float sizeDp, float radiusDp) {
        android.widget.ImageView iv = new android.widget.ImageView(c);
        iv.setImageResource(resId);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iv.setClipToOutline(true);
        iv.setBackground(round(c, 0x00000000, radiusDp));
        iv.setLayoutParams(new LinearLayout.LayoutParams(dpI(c, sizeDp), dpI(c, sizeDp)));
        return iv;
    }

    /** 胶囊标签（不可点击）。 */
    public static TextView tag(Context c, String s, int fg, int bg) {
        TextView t = text(c, s, 10.5f, fg, 1);
        t.setLetterSpacing(0.02f);
        t.setPadding(dpI(c, 9), dpI(c, 4), dpI(c, 9), dpI(c, 5));
        t.setBackground(round(c, bg, 20));
        return t;
    }

    /** 可点击的选项胶囊。 */
    public static TextView chip(Context c, String label, boolean selected, int accent) {
        TextView t = text(c, label, 13f, selected ? ON_ACCENT : INK2, selected ? 1 : 0);
        float r = dp(c, 18);
        GradientDrawable body;
        if (selected) {
            body = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{blend(accent, 0xFFFFFFFF, dark ? 0.16f : 0.12f), accent});
            body.setCornerRadius(r);
        } else {
            body = roundStroke(c, CARD, 18, CARD_LINE, 1f);
        }
        GradientDrawable mask = roundPx(0xFFFFFFFF, r);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(selected ? 0x40FFFFFF : alpha(accent, 0.16f)),
                body, mask));
        t.setPadding(dpI(c, 15), dpI(c, 9), dpI(c, 15), dpI(c, 10));
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** 小型文字按钮（「保存」「更换」这类）。 */
    public static TextView smallButton(Context c, String label, int fg, int bg, float radiusDp) {
        TextView t = text(c, label, 12.5f, fg, 1);
        float r = dp(c, radiusDp);
        GradientDrawable body = round(c, bg, radiusDp);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(fg, 0.18f)), body,
                roundPx(0xFFFFFFFF, r)));
        t.setPadding(dpI(c, 13), dpI(c, 7), dpI(c, 13), dpI(c, 8));
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** 去掉 TextView 默认的 extra 字体留白，用于数字大标题。 */
    public static TextView tight(TextView t) {
        t.setIncludeFontPadding(false);
        return t;
    }
}
