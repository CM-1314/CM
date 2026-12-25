package com.kongzan.formatmaster;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.kongzan.formatmaster.core.ArchiveTool;
import com.kongzan.formatmaster.core.ConvertEngine;
import com.kongzan.formatmaster.core.FileGateway;
import com.kongzan.formatmaster.core.Formats;
import com.kongzan.formatmaster.core.Progress;
import com.kongzan.formatmaster.ui.FlowLayout;
import com.kongzan.formatmaster.ui.GlassButton;
import com.kongzan.formatmaster.ui.HeroBackdrop;
import com.kongzan.formatmaster.ui.IconView;
import com.kongzan.formatmaster.ui.Toggle;
import com.kongzan.formatmaster.ui.Ui;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 格式大师主界面：三个主页面（格式转换 / 批量进行 / 应用中心）+ 通用转换 + 11 个工具 + 结果页。
 * v1.2.0：自动识别格式的「通用转换」、批量多选与批量下载、关于 / 赞助 / 设置（深色模式、功能排序）/ 指南 / 清缓存。
 * v1.3.0：赞助页内置赞赏码 + 分享，应用中心新增「开源协议」（开源项目，禁止商用与牟利）。
 * v1.3.1：jump3r 改为随仓库附带完整源码（third_party/jump3r，LGPL-2.1+），构建不再依赖预编译 jar。
 */
public class MainActivity extends Activity {

    // ------------------------------------------------------------------ 页面状态
    private static final int OVL_NONE = 0;
    private static final int OVL_UNIVERSAL = 1;
    private static final int OVL_TOOL = 2;

    private static final int TAB_CONVERT = 0;
    private static final int TAB_BATCH = 1;
    private static final int TAB_APPS = 2;

    private static final int APP_HOME = 0;
    private static final int APP_ABOUT = 1;
    private static final int APP_SPONSOR = 2;
    private static final int APP_SETTINGS = 3;
    private static final int APP_GUIDE = 4;
    private static final int APP_CACHE = 5;
    private static final int APP_LICENSE = 6;

    private static final int REQ_PICK = 1001;
    private static final int REQ_SAVE = 1002;
    private static final int REQ_SAVE_TREE = 1003;
    private static final int REQ_PICK_BATCH = 1004;

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final String VERSION = "1.3.1";
    private static final String BUILD_NO = "6";

    // ------------------------------------------------------------------ 工具目录
    private static final int M_VIDEO_AUDIO = 0;
    private static final int M_AUDIO_VIDEO = 1;
    private static final int M_AUDIO_CONVERT = 2;
    private static final int M_VIDEO_GIF = 3;
    private static final int M_ARCHIVE = 4;
    private static final int M_TEXT_IMAGE = 5;
    private static final int M_TEXT_PDF = 6;
    private static final int M_IMAGE_CONVERT = 7;
    private static final int M_IMAGE_PDF = 8;
    private static final int M_PDF_IMAGE = 9;
    private static final int M_DATA = 10;
    private static final int MODE_COUNT = 11;

    private static final String[] MODE_TITLES = {
            "视频转音频", "音频转视频", "音频格式转换", "视频转 GIF", "压缩包转换",
            "文本转长图", "文本转 PDF", "图片格式转换", "图片转 PDF", "PDF 转图片",
            "表格数据转换"};
    private static final String[] MODE_DESC = {
            "抽出音轨，导出 MP3 / M4A / WAV",
            "配上纯黑画面，导出 MP4",
            "MP3 / M4A / WAV 互转",
            "截取片段，合成循环动图",
            "ZIP、TAR、TAR.GZ 互转或解压",
            "长文本排成一张或几张大图",
            "把纯文本排成多页 A4 文档",
            "PNG / JPG / WEBP 互转与缩放",
            "适应图片比例，或排进一页 A4",
            "把 PDF 每页渲染成 PNG / JPG",
            "CSV、JSON、XML、YAML 等互转"};
    private static final int[] MODE_ICONS = {
            IconView.VIDEO_TO_AUDIO, IconView.AUDIO_TO_VIDEO, IconView.AUDIO, IconView.GIF,
            IconView.ARCHIVE, IconView.TEXT_TO_IMAGE, IconView.DOC_PDF, IconView.IMAGE,
            IconView.IMAGE_PDF, IconView.PDF_IMAGE, IconView.DATA};

    // ------------------------------------------------------------------ 视图与状态
    private FrameLayout root;
    private ScrollView scroll;
    private LinearLayout page;
    private boolean destroyed;

    private int tab = TAB_CONVERT;
    private int overlay = OVL_NONE;
    private int appPage = APP_HOME;
    private int toolMode = -1;

    private final List<Integer> order = new ArrayList<>();

    private Job uniJob = new Job();
    private Job toolJob;
    private Job pickJob;
    private boolean pickMulti;

    private final List<BatchItem> batch = new ArrayList<>();
    private boolean batchRunning;
    private int batchToken;
    private final Map<BatchItem, ProgressBar> batchBars = new IdentityHashMap<>();
    private final Map<BatchItem, TextView> batchMsgs = new IdentityHashMap<>();

    private int runToken;
    private Job activeJob;
    private ProgressBar jobBar;
    private TextView jobMsg;

    private File pendingSaveFile;
    private List<File> pendingTreeFiles;
    private String cacheNote = "";

    // ------------------------------------------------------------------ 数据类
    static final class Job {
        int fixedKind = -1;      // -1 通用自动识别；否则工具限定的源类型
        int[] allowed;           // 工具允许的目标格式；null 不限制
        int mode = -1;

        Uri uri;
        String name = "";
        long size = -1L;

        int kind = -1;
        int target = -1;
        Formats.Options opt = new Formats.Options();

        boolean converting;
        float progress;
        String progressMsg = "";

        List<File> files;
        String note = "";
        boolean truncated;
        String error;
        String doneTitle = "转换完成";
    }

    static final class BatchItem {
        Uri uri;
        String name = "";
        long size = -1L;
        int kind = -1;
        int target = -1;
        int state = 0;           // 0 待转换 1 转换中 2 完成 3 失败
        float progress;
        String msg = "";
        String error;
        List<File> files;
        String note = "";
        boolean truncated;
    }

    // ------------------------------------------------------------------ 生命周期
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.apply(Prefs.isDark(this));
        order.clear();
        order.addAll(Prefs.loadOrder(this, MODE_COUNT));
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.BG));
        root = new FrameLayout(this);
        setContentView(root);
        render(false);
        handleIncoming(getIntent());
    }

    /** 从别的应用「打开方式 / 分享」进来：直接带上文件进入通用转换。 */
    private void handleIncoming(Intent in) {
        if (in == null || !Intent.ACTION_VIEW.equals(in.getAction())) return;
        Uri u = in.getData();
        if (u == null) return;
        in.setAction(Intent.ACTION_MAIN); // 防止配置变化重建时重复处理
        tab = TAB_CONVERT;
        overlay = OVL_UNIVERSAL;
        if (uniJob == null) uniJob = new Job();
        acceptPicked(uniJob, u);
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (overlay != OVL_NONE) {
            overlay = OVL_NONE;
            render(false);
            return;
        }
        if (tab == TAB_APPS && appPage != APP_HOME) {
            appPage = APP_HOME;
            render(false);
            return;
        }
        if (tab != TAB_CONVERT) {
            tab = TAB_CONVERT;
            render(false);
            return;
        }
        super.onBackPressed();
    }

    // ------------------------------------------------------------------ 通用小工具
    private int dp(float v) {
        return Ui.dpI(this, v);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(MATCH, WRAP);
    }

    /** 尺寸与边距都按 dp 计；w / h 传 MATCH 或 WRAP 时保持原值。 */
    private LinearLayout.LayoutParams mm(int w, int h, int l, int t, int r, int b) {
        int ww = (w == MATCH || w == WRAP) ? w : dp(w);
        int hh = (h == MATCH || h == WRAP) ? h : dp(h);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ww, hh);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private LinearLayout.LayoutParams weight(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private static String message(Throwable e) {
        String m = e == null ? null : e.getMessage();
        if (m == null || m.trim().length() == 0) m = e == null ? "未知错误" : e.getClass().getSimpleName();
        return m;
    }

    private void applyChrome() {
        try {
            getWindow().setStatusBarColor(Ui.BG);
            getWindow().setNavigationBarColor(Ui.NAV);
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            if (Ui.dark) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        } catch (Throwable ignored) { }
    }

    // ------------------------------------------------------------------ 配色映射
    private static int accentOf(int m) {
        switch (m) {
            case M_VIDEO_AUDIO:
            case M_AUDIO_VIDEO:
                return Ui.ACCENT;
            case M_AUDIO_CONVERT:
            case M_DATA:
                return Ui.TEAL;
            case M_VIDEO_GIF:
            case M_ARCHIVE:
                return Ui.AMBER;
            case M_TEXT_IMAGE:
            case M_TEXT_PDF:
                return Ui.VIOLET;
            default:
                return Ui.GREEN;
        }
    }

    private static int softOf(int m) {
        switch (m) {
            case M_VIDEO_AUDIO:
            case M_AUDIO_VIDEO:
                return Ui.ACCENT_SOFT;
            case M_AUDIO_CONVERT:
            case M_DATA:
                return Ui.TEAL_SOFT;
            case M_VIDEO_GIF:
            case M_ARCHIVE:
                return Ui.AMBER_SOFT;
            case M_TEXT_IMAGE:
            case M_TEXT_PDF:
                return Ui.VIOLET_SOFT;
            default:
                return Ui.GREEN_SOFT;
        }
    }

    /** 工具限定的源文件类型（和 Formats.K_* 对应）。 */
    private static int modeKind(int m) {
        switch (m) {
            case M_VIDEO_AUDIO:
            case M_VIDEO_GIF:
                return Formats.K_VIDEO;
            case M_AUDIO_VIDEO:
            case M_AUDIO_CONVERT:
                return Formats.K_AUDIO;
            case M_ARCHIVE:
                return Formats.K_ARCHIVE;
            case M_TEXT_IMAGE:
            case M_TEXT_PDF:
                return Formats.K_TEXT;
            case M_IMAGE_CONVERT:
            case M_IMAGE_PDF:
                return Formats.K_IMAGE;
            case M_PDF_IMAGE:
                return Formats.K_PDF;
            case M_DATA:
                return Formats.K_TABLE;
            default:
                return Formats.K_UNKNOWN;
        }
    }

    /** 工具允许的目标格式（Formats 目标常量）。 */
    private static int[] modeAllowed(int m) {
        switch (m) {
            case M_VIDEO_AUDIO: return new int[]{Formats.MP3, Formats.M4A, Formats.WAV};
            case M_AUDIO_VIDEO: return new int[]{Formats.MP4};
            case M_AUDIO_CONVERT: return new int[]{Formats.MP3, Formats.M4A, Formats.WAV};
            case M_VIDEO_GIF: return new int[]{Formats.GIF};
            case M_ARCHIVE: return new int[]{Formats.ZIP, Formats.TAR, Formats.TARGZ};
            case M_TEXT_IMAGE: return new int[]{Formats.PNG, Formats.JPG, Formats.WEBP};
            case M_TEXT_PDF: return new int[]{Formats.PDF};
            case M_IMAGE_CONVERT: return new int[]{Formats.PNG, Formats.JPG, Formats.WEBP, Formats.BMP, Formats.ICO};
            case M_IMAGE_PDF: return new int[]{Formats.PDF};
            case M_PDF_IMAGE: return new int[]{Formats.PNG, Formats.JPG, Formats.WEBP};
            case M_DATA: return new int[]{Formats.JSON, Formats.CSV, Formats.TSV, Formats.XML, Formats.YAML, Formats.HTML};
            default: return new int[0];
        }
    }

    private String pickHint(int m) {
        switch (m) {
            case M_VIDEO_AUDIO:
            case M_VIDEO_GIF:
                return "选一个视频：MP4 / MOV / MKV / WEBM / AVI / 3GP 等";
            case M_AUDIO_VIDEO:
            case M_AUDIO_CONVERT:
                return "选一个音频：MP3 / M4A / AAC / WAV / FLAC / OGG 等";
            case M_ARCHIVE:
                return "选一个压缩包：ZIP / TAR / TAR.GZ";
            case M_TEXT_IMAGE:
            case M_TEXT_PDF:
                return "选一个文本文件：TXT / MD / HTML / RTF / XML 等";
            case M_IMAGE_CONVERT:
            case M_IMAGE_PDF:
                return "选一张图片：PNG / JPG / WEBP / BMP / GIF / HEIC 等";
            case M_PDF_IMAGE:
                return "选一个 PDF 文档";
            case M_DATA:
                return "选一个表格或数据文件：CSV / TSV / JSON";
            default:
                return "选一个要转换的文件";
        }
    }

    private static int iconForKind(int kind) {
        switch (kind) {
            case Formats.K_VIDEO: return IconView.AUDIO_TO_VIDEO;
            case Formats.K_AUDIO: return IconView.AUDIO;
            case Formats.K_IMAGE: return IconView.IMAGE;
            case Formats.K_PDF: return IconView.DOC_PDF;
            case Formats.K_TEXT: return IconView.TEXT_TO_IMAGE;
            case Formats.K_TABLE: return IconView.DATA;
            case Formats.K_ARCHIVE: return IconView.ARCHIVE;
            default: return IconView.UNIVERSAL;
        }
    }

    private static int accentForKind(int kind) {
        switch (kind) {
            case Formats.K_VIDEO: return Ui.ACCENT;
            case Formats.K_AUDIO: return Ui.VIOLET;
            case Formats.K_IMAGE: return Ui.GREEN;
            case Formats.K_PDF: return Ui.AMBER;
            case Formats.K_TEXT: return Ui.VIOLET;
            case Formats.K_TABLE: return Ui.TEAL;
            case Formats.K_ARCHIVE: return Ui.AMBER;
            default: return Ui.INK3;
        }
    }

    private static int softForKind(int kind) {
        switch (kind) {
            case Formats.K_VIDEO: return Ui.ACCENT_SOFT;
            case Formats.K_AUDIO: return Ui.VIOLET_SOFT;
            case Formats.K_IMAGE: return Ui.GREEN_SOFT;
            case Formats.K_PDF: return Ui.AMBER_SOFT;
            case Formats.K_TEXT: return Ui.VIOLET_SOFT;
            case Formats.K_TABLE: return Ui.TEAL_SOFT;
            case Formats.K_ARCHIVE: return Ui.AMBER_SOFT;
            default: return Ui.TINT;
        }
    }

    private static String mimeForKind(int kind) {
        switch (kind) {
            case Formats.K_VIDEO: return "video/*";
            case Formats.K_AUDIO: return "audio/*";
            case Formats.K_IMAGE: return "image/*";
            case Formats.K_PDF: return "application/pdf";
            default: return "*/*"; // 文本 / 表格 / 压缩包扩展名多，交给系统展示全部文件，选完再按后缀校验
        }
    }

    private List<Integer> orderedModes() {
        return new ArrayList<>(order);
    }

    // ------------------------------------------------------------------ 页面骨架
    private void render(boolean keepScroll) {
        if (destroyed) return;
        int keepY = keepScroll && scroll != null ? scroll.getScrollY() : 0;
        jobBar = null;
        jobMsg = null;
        batchBars.clear();
        batchMsgs.clear();
        applyChrome();
        root.removeAllViews();

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        LinearLayout pg = Ui.column(this);
        boolean jobPage = overlay != OVL_NONE;
        boolean appSub = !jobPage && tab == TAB_APPS && appPage != APP_HOME;
        int bottomPad = (jobPage || appSub) ? 36 : 122;
        pg.setPadding(dp(20), dp(18), dp(20), dp(bottomPad));
        pg.setBackgroundColor(Ui.BG);
        sv.addView(pg, new ScrollView.LayoutParams(MATCH, WRAP));
        root.addView(sv, new FrameLayout.LayoutParams(MATCH, MATCH));
        scroll = sv;
        page = pg;

        if (overlay == OVL_UNIVERSAL) {
            buildJobPage(uniJob, true);
        } else if (overlay == OVL_TOOL) {
            buildJobPage(toolJob, false);
        } else if (appSub) {
            buildAppSub();
        } else {
            buildTab();
            addBottomNav();
        }

        if (keepScroll && keepY > 0) {
            final ScrollView fsv = sv;
            final int fy = keepY;
            fsv.post(new Runnable() {
                @Override
                public void run() {
                    fsv.scrollTo(0, fy);
                }
            });
        }
    }

    private void buildTab() {
        if (tab == TAB_CONVERT) buildConvertTab();
        else if (tab == TAB_BATCH) buildBatchTab();
        else buildAppsHome();
    }

    private void addBottomNav() {
        final int[] icons = {IconView.UNIVERSAL, IconView.BATCH, IconView.APPS};
        final String[] labels = {"转换", "批量", "应用"};
        LinearLayout wrap = Ui.column(this);
        wrap.addView(Ui.hairline(this));
        LinearLayout row = Ui.row(this);
        row.setBackgroundColor(Ui.NAV);
        row.setPadding(dp(12), dp(9), dp(12), dp(12));
        for (int i = 0; i < 3; i++) {
            final int t = i;
            boolean sel = tab == i;
            LinearLayout item = Ui.column(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(Ui.alpha(Ui.ACCENT, 0.10f)),
                    null, Ui.round(this, 0xFFFFFFFF, 16)));
            item.setClickable(true);
            item.setFocusable(true);
            FrameLayout pill = new FrameLayout(this);
            if (sel) pill.setBackground(Ui.round(this, Ui.ACCENT_SOFT, 14));
            IconView ic = new IconView(this, icons[i]);
            ic.setColor(sel ? Ui.ACCENT : Ui.INK3);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(21), dp(21));
            ip.gravity = Gravity.CENTER;
            pill.addView(ic, ip);
            item.addView(pill, new LinearLayout.LayoutParams(dp(52), dp(28)));
            TextView lb = Ui.text(this, labels[i], 10.5f, sel ? Ui.ACCENT : Ui.INK3, sel ? 1 : 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            lp.topMargin = dp(3);
            item.addView(lb, lp);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (tab != t || appPage != APP_HOME || overlay != OVL_NONE) {
                        overlay = OVL_NONE;
                        tab = t;
                        appPage = APP_HOME;
                        render(false);
                    }
                }
            });
            row.addView(item, new LinearLayout.LayoutParams(0, WRAP, 1f));
        }
        wrap.addView(row, matchWrap());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(MATCH, WRAP);
        lp.gravity = Gravity.BOTTOM;
        root.addView(wrap, lp);
    }

    // ------------------------------------------------------------------ 版头 / 版尾
    private LinearLayout brandRow() {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.appIcon(this, R.mipmap.ic_launcher, 40, 11));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.serif(this, "格式大师", 20f, Ui.INK, true));
        TextView en = Ui.mono(this, "FORMAT MASTER · V" + VERSION, 8.5f, Ui.INK3);
        en.setLetterSpacing(0.12f);
        col.addView(en, mm(WRAP, WRAP, 0, 4, 0, 0));
        row.addView(col, weight(11, 0, 0, 0));
        row.addView(Ui.tag(this, "本地 · 离线", Ui.ACCENT, Ui.ACCENT_SOFT));
        return row;
    }

    private LinearLayout titleBlock(String zh, String en, String sub, int accent) {
        LinearLayout col = Ui.column(this);
        LinearLayout r = Ui.row(this);
        r.addView(Ui.serif(this, zh, 25f, Ui.INK, true), new LinearLayout.LayoutParams(WRAP, WRAP));
        TextView e = Ui.mono(this, en, 9.5f, accent);
        e.setLetterSpacing(0.16f);
        r.addView(e, mm(WRAP, WRAP, 10, 4, 0, 0));
        col.addView(r);
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.text(this, sub, 12.5f, Ui.INK2, 0);
            s.setLineSpacing(dp(3), 1f);
            col.addView(s, mm(MATCH, WRAP, 0, 7, 0, 0));
        }
        return col;
    }

    private LinearLayout backBar(final Runnable onClick) {
        FrameLayout btn = new FrameLayout(this);
        btn.setBackground(new RippleDrawable(ColorStateList.valueOf(Ui.alpha(Ui.INK, 0.10f)),
                Ui.roundStroke(this, Ui.CARD, 21, Ui.CARD_LINE, 1f), Ui.round(this, 0xFFFFFFFF, 21)));
        IconView ic = new IconView(this, IconView.RETURN);
        ic.setColor(Ui.INK);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(20), dp(20));
        ip.gravity = Gravity.CENTER;
        btn.addView(ic, ip);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setContentDescription("返回");
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onClick.run();
            }
        });
        LinearLayout row = Ui.row(this);
        row.addView(btn, new LinearLayout.LayoutParams(dp(42), dp(42)));
        return row;
    }

    private void addFooter() {
        page.addView(Ui.space(this, 28));
        TextView q = Ui.serif(this, "把格式的麻烦，留在本机。", 13.5f, Ui.INK3, false);
        q.setGravity(Gravity.CENTER);
        page.addView(q, matchWrap());
        TextView c = Ui.text(this, "版权所有 © CM程沐", 11f, Ui.INK3, 0);
        c.setGravity(Gravity.CENTER);
        page.addView(c, mm(MATCH, WRAP, 0, 8, 0, 0));
    }


    // ------------------------------------------------------------------ 首页：格式转换
    private void buildConvertTab() {
        page.addView(brandRow(), matchWrap());
        page.addView(Ui.space(this, 18));

        // 通用转换：置顶大卡
        FrameLayout hero = new FrameLayout(this);
        hero.addView(new HeroBackdrop(this), new FrameLayout.LayoutParams(MATCH, MATCH));
        hero.setClickable(true);
        hero.setFocusable(true);
        hero.setContentDescription("通用转换");
        hero.setForeground(new RippleDrawable(ColorStateList.valueOf(0x38FFFFFF), null,
                Ui.round(this, 0xFFFFFFFF, 24)));

        IconView mark = new IconView(this, IconView.UNIVERSAL);
        mark.setColor(Ui.alpha(0xFFFFFFFF, 0.20f));
        mark.setClickable(false);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(dp(118), dp(118));
        mp.gravity = Gravity.BOTTOM | Gravity.END;
        mp.setMargins(0, 0, dp(6), dp(2));
        hero.addView(mark, mp);

        LinearLayout inner = Ui.column(this);
        inner.setPadding(dp(20), dp(19), dp(20), dp(20));
        inner.setClickable(false);
        TextView overline = Ui.label(this, "UNIVERSAL · 通用转换", Ui.alpha(0xFFFFFFFF, 0.86f));
        overline.setLetterSpacing(0.16f);
        inner.addView(overline);
        inner.addView(Ui.serif(this, "万能格式转换", 27f, 0xFFFFFFFF, true), mm(WRAP, WRAP, 0, 11, 0, 0));
        TextView hs = Ui.text(this, "选一个文件，自动识别它能转成哪些格式", 12.5f, Ui.alpha(0xFFFFFFFF, 0.86f), 0);
        hs.setLineSpacing(dp(2), 1f);
        inner.addView(hs, mm(MATCH, WRAP, 0, 8, 0, 0));

        FlowLayout hf = new FlowLayout(this);
        hf.setGaps(dp(7), dp(7));
        TextView p1 = Ui.text(this, "23 种目标格式", 11f, 0xFFFFFFFF, 1);
        p1.setPadding(dp(10), dp(5), dp(10), dp(6));
        p1.setBackground(Ui.roundStroke(this, Ui.alpha(0xFFFFFFFF, 0.14f), 20, Ui.alpha(0xFFFFFFFF, 0.30f), 1f));
        hf.addView(p1);
        TextView p2 = Ui.text(this, "7 大类文件", 11f, 0xFFFFFFFF, 1);
        p2.setPadding(dp(10), dp(5), dp(10), dp(6));
        p2.setBackground(Ui.roundStroke(this, Ui.alpha(0xFFFFFFFF, 0.14f), 20, Ui.alpha(0xFFFFFFFF, 0.30f), 1f));
        hf.addView(p2);
        inner.addView(hf, mm(WRAP, WRAP, 0, 16, 0, 0));
        hero.addView(inner, new FrameLayout.LayoutParams(MATCH, WRAP));
        hero.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUniversal();
            }
        });
        page.addView(hero, new LinearLayout.LayoutParams(MATCH, dp(176)));

        page.addView(Ui.space(this, 26));

        // 常用工具
        LinearLayout tHead = Ui.row(this);
        tHead.addView(Ui.sectionHead(this, "常用工具", "TOOLS", Ui.ACCENT), new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView tCount = Ui.mono(this, MODE_COUNT + " 个", 10.5f, Ui.INK3);
        tHead.addView(tCount);
        page.addView(tHead, matchWrap());
        page.addView(Ui.space(this, 12));

        List<Integer> modes = orderedModes();
        int rows = (modes.size() + 1) / 2;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = Ui.row(this);
            row.setBaselineAligned(false);
            for (int c = 0; c < 2; c++) {
                int idx = r * 2 + c;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(134), 1f);
                if (idx < modes.size()) {
                    if (c == 1) lp.leftMargin = dp(12);
                    row.addView(toolCard(modes.get(idx), idx), lp);
                } else {
                    if (c == 1) lp.leftMargin = dp(12);
                    row.addView(new View(this), lp);
                }
            }
            page.addView(row, mm(MATCH, WRAP, 0, 0, 0, r == rows - 1 ? 0 : 12));
        }

        addFooter();
    }

    private LinearLayout toolCard(final int mode, int idx) {
        int accent = accentOf(mode);
        int soft = softOf(mode);
        LinearLayout card = Ui.clickableCard(this, accent, 20);
        card.setPadding(dp(14), dp(13), dp(13), dp(12));
        LinearLayout top = Ui.row(this);
        top.addView(Ui.iconTile(this, accent, soft, 34, 11, MODE_ICONS[mode], 18));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(Ui.mono(this, String.format(Locale.ROOT, "%02d", idx + 1), 10f, Ui.alpha(Ui.INK3, 0.85f)));
        card.addView(top, matchWrap());
        card.addView(Ui.space(this, 9));
        TextView t = Ui.text(this, MODE_TITLES[mode], 14.5f, Ui.INK, 1);
        t.setSingleLine(true);
        card.addView(t, matchWrap());
        TextView d = Ui.text(this, MODE_DESC[mode], 11.2f, Ui.INK2, 0);
        d.setMaxLines(2);
        d.setEllipsize(TextUtils.TruncateAt.END);
        d.setLineSpacing(dp(1.5f), 1f);
        card.addView(d, mm(MATCH, WRAP, 0, 5, 0, 0));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openTool(mode);
            }
        });
        return card;
    }

    // ------------------------------------------------------------------ 通用 / 工具任务页
    private void openUniversal() {
        overlay = OVL_UNIVERSAL;
        if (uniJob == null) uniJob = new Job();
        render(false);
    }

    private void openTool(int m) {
        if (toolJob == null || toolJob.mode != m) {
            toolJob = new Job();
            toolJob.mode = m;
            toolJob.fixedKind = modeKind(m);
            toolJob.allowed = modeAllowed(m);
        }
        toolMode = m;
        overlay = OVL_TOOL;
        render(false);
    }

    private static String modeEn(int m) {
        switch (m) {
            case M_VIDEO_AUDIO: return "VIDEO → AUDIO";
            case M_AUDIO_VIDEO: return "AUDIO → BLACK VIDEO";
            case M_AUDIO_CONVERT: return "AUDIO CONVERT";
            case M_VIDEO_GIF: return "VIDEO → GIF";
            case M_ARCHIVE: return "ARCHIVE";
            case M_TEXT_IMAGE: return "TEXT → IMAGE";
            case M_TEXT_PDF: return "TEXT → PDF";
            case M_IMAGE_CONVERT: return "IMAGE CONVERT";
            case M_IMAGE_PDF: return "IMAGE → PDF";
            case M_PDF_IMAGE: return "PDF → IMAGE";
            case M_DATA: return "DATA CONVERT";
            default: return "TOOL";
        }
    }

    /** 任务页可选的候选目标（按源文件类型过滤；工具再收窄到允许的子集）。 */
    private static int[] targetChoices(Job job) {
        if (job.kind < 0) return new int[0];
        int[] all = Formats.targetsFor(job.kind, Formats.extOf(job.name));
        if (job.allowed == null) return all;
        ArrayList<Integer> out = new ArrayList<>();
        for (int t : all) if (Formats.contains(job.allowed, t)) out.add(t);
        int[] arr = new int[out.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = out.get(i);
        return arr;
    }

    private void pickFileFor(Job job, boolean multiple) {
        if (job.converting) return;
        pickJob = job;
        pickMulti = multiple;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(job.fixedKind >= 0 ? mimeForKind(job.fixedKind) : "*/*");
        if (multiple) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            toast("打不开文件选择器：" + message(e));
        }
    }

    private void buildJobPage(final Job job, final boolean universal) {
        final int accent = universal ? Ui.ACCENT : accentOf(job.mode);
        final int soft = universal ? Ui.ACCENT_SOFT : softOf(job.mode);

        page.addView(backBar(new Runnable() {
            @Override
            public void run() {
                overlay = OVL_NONE;
                render(false);
            }
        }), matchWrap());
        page.addView(Ui.space(this, 12));

        LinearLayout tb = Ui.column(this);
        LinearLayout tr = Ui.row(this);
        tr.addView(Ui.serif(this, universal ? "通用转换" : MODE_TITLES[job.mode], 24f, Ui.INK, true));
        TextView en = Ui.mono(this, universal ? "AUTO DETECT" : modeEn(job.mode), 9f, accent);
        en.setLetterSpacing(0.14f);
        tr.addView(en, mm(WRAP, WRAP, 10, 4, 0, 0));
        tb.addView(tr);
        TextView sub = Ui.text(this, universal
                ? "上传文件后自动识别类型，再列出它能转成的所有格式。"
                : pickHint(job.mode), 12.5f, Ui.INK2, 0);
        sub.setLineSpacing(dp(3), 1f);
        tb.addView(sub, mm(MATCH, WRAP, 0, 7, 0, 0));
        page.addView(tb);
        page.addView(Ui.space(this, 16));

        // ---------- 还没选文件
        if (job.uri == null) {
            LinearLayout card = Ui.clickableCard(this, accent, 22);
            card.setPadding(dp(20), dp(28), dp(20), dp(26));
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.addView(Ui.iconTile(this, accent, soft, 68, 22,
                    universal ? IconView.UNIVERSAL : MODE_ICONS[job.mode], 32));
            card.addView(Ui.serif(this, "选择一个文件", 18f, Ui.INK, true), mm(WRAP, WRAP, 0, 16, 0, 0));
            TextView hint = Ui.text(this, universal
                    ? "视频 / 音频 / 图片 / PDF / 文档 / 表格 / 压缩包"
                    : pickHint(job.mode), 12.5f, Ui.INK2, 0);
            hint.setGravity(Gravity.CENTER);
            hint.setLineSpacing(dp(2), 1f);
            card.addView(hint, mm(MATCH, WRAP, 0, 7, 0, 0));
            TextView up = Ui.text(this, "＋ 点这里选择文件", 13f, accent, 1);
            up.setPadding(dp(14), dp(8), dp(14), dp(9));
            up.setBackground(Ui.round(this, soft, 16));
            card.addView(up, mm(WRAP, WRAP, 0, 16, 0, 0));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickFileFor(job, false);
                }
            });
            page.addView(card, matchWrap());
            page.addView(privacyRow(), mm(MATCH, WRAP, 0, 16, 0, 0));

            // 能力清单
            page.addView(Ui.space(this, 24));
            if (universal) {
                page.addView(Ui.sectionHead(this, "能识别的文件", "INPUTS", Ui.ACCENT));
                page.addView(Ui.space(this, 11));
                FlowLayout f = new FlowLayout(this);
                f.setGaps(dp(8), dp(8));
                for (int k = 0; k < Formats.K_UNKNOWN; k++) {
                    f.addView(Ui.tag(this, Formats.KIND_NAMES[k], accentForKind(k), softForKind(k)));
                }
                page.addView(f, matchWrap());
            } else {
                page.addView(Ui.sectionHead(this, "可输出格式", "OUTPUTS", accent));
                page.addView(Ui.space(this, 11));
                FlowLayout f = new FlowLayout(this);
                f.setGaps(dp(8), dp(8));
                int[] allowed = job.allowed == null ? new int[0] : job.allowed;
                for (int t : allowed) {
                    f.addView(Ui.tag(this, Formats.LABELS[t] + " · " + Formats.TAGS[t], accent, soft));
                }
                page.addView(f, matchWrap());
            }
            return;
        }

        // ---------- 已选文件卡
        LinearLayout fcard = Ui.card(this);
        fcard.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout fr = Ui.row(this);
        fr.addView(Ui.iconTile(this, job.kind >= 0 ? accentForKind(job.kind) : accent,
                job.kind >= 0 ? softForKind(job.kind) : soft, 46, 14,
                job.kind >= 0 ? iconForKind(job.kind) : IconView.UNIVERSAL, 24));
        LinearLayout fc = Ui.column(this);
        TextView fn = Ui.text(this, job.name, 14f, Ui.INK, 1);
        fn.setSingleLine(true);
        fn.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        fc.addView(fn, matchWrap());
        String meta = (job.kind >= 0 && job.kind < Formats.KIND_NAMES.length
                ? Formats.KIND_NAMES[job.kind] : "未知格式")
                + (job.size >= 0 ? " · " + FileGateway.prettySize(job.size) : "");
        fc.addView(Ui.text(this, meta, 11.5f, Ui.INK3, 0), mm(WRAP, WRAP, 0, 5, 0, 0));
        fr.addView(fc, weight(11, 0, 10, 0));
        TextView change = Ui.smallButton(this, "更换", accent, soft, 14);
        change.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickFileFor(job, false);
            }
        });
        fr.addView(change);
        fcard.addView(fr);
        page.addView(fcard, matchWrap());

        if (job.target < 0) {
            if (job.error != null) {
                TextView err = Ui.text(this, job.error, 12.5f, Ui.ERROR, 0);
                err.setLineSpacing(dp(2), 1f);
                page.addView(err, mm(MATCH, WRAP, 4, 12, 4, 0));
            }
            return;
        }

        // ---------- 目标格式
        page.addView(Ui.space(this, 20));
        final int[] choices = targetChoices(job);
        LinearLayout hr = Ui.row(this);
        hr.addView(Ui.sectionHead(this, universal ? "可转换为" : "目标格式", "OUTPUT", accent),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        hr.addView(Ui.mono(this, choices.length + " 种可选", 10f, Ui.INK3));
        page.addView(hr, matchWrap());
        page.addView(Ui.space(this, 11));
        FlowLayout flow = new FlowLayout(this);
        flow.setGaps(dp(8), dp(8));
        for (final int t : choices) {
            TextView chip = Ui.chip(this, Formats.LABELS[t], t == job.target, accent);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (job.converting || job.target == t) return;
                    job.target = t;
                    job.opt = new Formats.Options();
                    job.files = null;
                    job.error = null;
                    job.note = "";
                    job.truncated = false;
                    render(true);
                }
            });
            flow.addView(chip);
        }
        page.addView(flow, matchWrap());

        // 一句话解释
        LinearLayout descBox = Ui.row(this);
        descBox.setBackground(Ui.round(this, Ui.TINT, 14));
        descBox.setPadding(dp(12), dp(12), dp(12), dp(12));
        View bar = new View(this);
        bar.setBackground(Ui.round(this, accent, 2));
        descBox.addView(bar, new LinearLayout.LayoutParams(dp(3), dp(18)));
        TextView d = Ui.text(this, Formats.describe(job.kind, job.target), 12.5f, Ui.INK2, 0);
        d.setLineSpacing(dp(2), 1f);
        descBox.addView(d, weight(10, 0, 0, 0));
        page.addView(descBox, mm(MATCH, WRAP, 0, 12, 0, 0));

        // ---------- 选项组
        ArrayList<Formats.OptGroup> groups = Formats.optionGroups(job.kind, job.target, job.opt);
        if (!groups.isEmpty()) {
            page.addView(Ui.space(this, 18));
            for (int gi = 0; gi < groups.size(); gi++) {
                final Formats.OptGroup g = groups.get(gi);
                if (gi > 0) page.addView(Ui.space(this, 12));
                page.addView(Ui.text(this, g.title, 12f, Ui.INK3, 1), mm(MATCH, WRAP, 2, 0, 0, 8));
                FlowLayout of = new FlowLayout(this);
                of.setGaps(dp(8), dp(8));
                for (int i = 0; i < g.labels.length; i++) {
                    final int idx = i;
                    final int key = g.key;
                    TextView ch = Ui.chip(this, g.labels[i], i == g.selected, accent);
                    ch.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (job.converting || idx == g.selected) return;
                            Formats.setOption(job.opt, key, idx);
                            job.files = null;
                            job.error = null;
                            render(true);
                        }
                    });
                    of.addView(ch);
                }
                page.addView(of, matchWrap());
            }
        }

        page.addView(Ui.space(this, 20));

        // ---------- 操作区
        if (job.files == null || job.converting) {
            GlassButton cta = new GlassButton(this,
                    job.converting ? "正在转换…" : "开始转换 · " + Formats.LABELS[job.target],
                    GlassButton.PRIMARY, accent);
            cta.setBusy(job.converting);
            cta.setEnabled(!job.converting);
            cta.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startJob(job);
                }
            });
            page.addView(cta, new LinearLayout.LayoutParams(MATCH, dp(54)));

            if ((job.mode == M_ARCHIVE && !universal) || (universal && job.kind == Formats.K_ARCHIVE)) {
                GlassButton ex = new GlassButton(this, "解压到文件夹", GlassButton.SUBTLE, accent);
                ex.setEnabled(!job.converting);
                ex.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startExtract(job);
                    }
                });
                LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(MATCH, dp(48));
                ep.topMargin = dp(10);
                page.addView(ex, ep);
            }

            if (job.error != null && !job.converting) {
                TextView err = Ui.text(this, job.error, 12.5f, Ui.ERROR, 0);
                err.setGravity(Gravity.CENTER);
                err.setLineSpacing(dp(2), 1f);
                page.addView(err, mm(MATCH, WRAP, 6, 12, 6, 0));
            }

            if (job.converting) {
                LinearLayout pc = Ui.card(this);
                pc.setPadding(dp(14), dp(13), dp(14), dp(14));
                TextView msg = Ui.text(this, job.progressMsg.length() > 0 ? job.progressMsg : "正在准备", 12f, Ui.INK2, 0);
                msg.setSingleLine(true);
                msg.setEllipsize(TextUtils.TruncateAt.END);
                pc.addView(msg, matchWrap());
                ProgressBar pbar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                pbar.setMax(100);
                pbar.setProgress(Math.round(job.progress * 100f));
                pbar.setProgressTintList(ColorStateList.valueOf(accent));
                pbar.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.alpha(accent, 0.16f)));
                pc.addView(pbar, mm(MATCH, 8, 0, 10, 0, 0));
                jobMsg = msg;
                jobBar = pbar;
                page.addView(pc, mm(MATCH, WRAP, 0, 12, 0, 0));
            }
        } else {
            appendResult(page, job, accent);
            TextView again = Ui.text(this, "换一个目标格式或选项，可以继续转换。", 11.5f, Ui.INK3, 0);
            again.setGravity(Gravity.CENTER);
            page.addView(again, mm(MATCH, WRAP, 0, 12, 0, 0));
        }
    }

    private LinearLayout privacyRow() {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER);
        r.addView(Ui.iconTile(this, Ui.INK3, Ui.TINT, 24, 12, IconView.LOCK, 12));
        TextView t = Ui.text(this, "文件只在本机处理，不会上传、无需联网", 11.5f, Ui.INK3, 0);
        r.addView(t, mm(WRAP, WRAP, 7, 0, 0, 0));
        return r;
    }

    // ------------------------------------------------------------------ 结果卡
    private void appendResult(LinearLayout parent, final Job job, int accent) {
        final List<File> files = job.files;
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(16), dp(15), dp(16), dp(16));

        LinearLayout head = Ui.row(this);
        head.addView(Ui.iconTile(this, Ui.GREEN, Ui.GREEN_SOFT, 34, 17, IconView.CHECK, 18));
        LinearLayout hc = Ui.column(this);
        hc.addView(Ui.serif(this, job.doneTitle, 17f, Ui.INK, true));
        String meta = (job.note != null && job.note.length() > 0 ? job.note + " · " : "")
                + "共 " + files.size() + " 个文件"
                + (job.truncated ? "（内容较长，已截取一部分）" : "");
        TextView hm = Ui.text(this, meta, 11.5f, Ui.INK3, 0);
        hm.setLineSpacing(dp(2), 1f);
        hc.addView(hm, mm(MATCH, WRAP, 0, 5, 0, 0));
        head.addView(hc, weight(10, 0, 0, 0));
        card.addView(head);

        int show = Math.min(files.size(), 6);
        for (int i = 0; i < show; i++) {
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(MATCH, WRAP);
            hp.topMargin = dp(i == 0 ? 13 : 0);
            card.addView(Ui.hairline(this), hp);
            card.addView(resultFileRow(files.get(i), accent));
        }
        if (files.size() > show) {
            card.addView(Ui.text(this, "还有 " + (files.size() - show) + " 个文件，会在保存时一并导出", 11.5f, Ui.INK3, 0),
                    mm(MATCH, WRAP, 0, 9, 0, 0));
        }

        if (files.size() == 1) {
            final File f = files.get(0);
            GlassButton save = new GlassButton(this, "保存到手机", GlassButton.PRIMARY, accent);
            save.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    saveFile(f);
                }
            });
            card.addView(save, mm(MATCH, 50, 0, 15, 0, 0));
        } else {
            GlassButton saveAll = new GlassButton(this, "保存全部（" + files.size() + " 个文件）", GlassButton.PRIMARY, accent);
            saveAll.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    saveTree(new ArrayList<>(files));
                }
            });
            card.addView(saveAll, mm(MATCH, 50, 0, 15, 0, 0));
            TextView tip = Ui.text(this, "会一次放进你选定的文件夹", 11f, Ui.INK3, 0);
            tip.setGravity(Gravity.CENTER);
            card.addView(tip, mm(MATCH, WRAP, 0, 9, 0, 0));
        }
        parent.addView(card, matchWrap());
    }

    private LinearLayout resultFileRow(final File f, int accent) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(11), 0, dp(11));
        int kind = Formats.detectKind(f.getName());
        int fc = kind >= 0 && kind < Formats.K_UNKNOWN ? accentForKind(kind) : accent;
        int fs = kind >= 0 && kind < Formats.K_UNKNOWN ? softForKind(kind) : Ui.alpha(accent, 0.12f);
        row.addView(Ui.iconTile(this, fc, fs, 32, 10, kind < Formats.K_UNKNOWN ? iconForKind(kind) : IconView.FOLDER, 17));
        LinearLayout col = Ui.column(this);
        TextView n = Ui.text(this, f.getName(), 13f, Ui.INK, 1);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        col.addView(n, matchWrap());
        col.addView(Ui.text(this, FileGateway.prettySize(f.length()), 11f, Ui.INK3, 0), mm(WRAP, WRAP, 0, 4, 0, 0));
        row.addView(col, weight(10, 0, 8, 0));
        TextView save = Ui.smallButton(this, "保存", accent, Ui.alpha(accent, 0.12f), 14);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveFile(f);
            }
        });
        row.addView(save);
        return row;
    }

    // ------------------------------------------------------------------ 单文件转换
    private void startJob(final Job job) {
        if (job.converting || job.uri == null || job.target < 0) return;
        job.converting = true;
        job.files = null;
        job.error = null;
        job.note = "";
        job.truncated = false;
        job.progress = 0f;
        job.progressMsg = "正在准备";
        job.doneTitle = "转换完成";
        final int token = ++runToken;
        activeJob = job;
        render(true);

        final Progress cb = new Progress() {
            @Override
            public void onProgress(final float fraction, final String message) {
                job.progress = fraction;
                job.progressMsg = message == null ? "" : message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || token != runToken || activeJob != job) return;
                        if (jobBar != null) jobBar.setProgress(Math.round(fraction * 100f));
                        if (jobMsg != null && message != null && message.length() > 0) jobMsg.setText(message);
                    }
                });
            }
        };

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    ConvertEngine.Result r = ConvertEngine.run(MainActivity.this, job.uri, job.name,
                            job.target, job.opt, cb);
                    job.files = new ArrayList<>(r.files);
                    job.note = r.note == null ? "" : r.note;
                    job.truncated = r.truncated;
                } catch (Throwable e) {
                    job.error = message(e);
                    job.files = null;
                }
                job.converting = false;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || token != runToken) return;
                        render(true);
                    }
                });
            }
        }, "convert-job").start();
    }

    private void startExtract(final Job job) {
        if (job.converting || job.uri == null) return;
        job.converting = true;
        job.files = null;
        job.error = null;
        job.progress = 0f;
        job.progressMsg = "正在解压";
        job.doneTitle = "解压完成";
        final int token = ++runToken;
        activeJob = job;
        render(true);

        final Progress cb = new Progress() {
            @Override
            public void onProgress(final float fraction, final String message) {
                job.progress = fraction;
                job.progressMsg = message == null ? "" : message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || token != runToken || activeJob != job) return;
                        if (jobBar != null) jobBar.setProgress(Math.round(fraction * 100f));
                        if (jobMsg != null && message != null && message.length() > 0) jobMsg.setText(message);
                    }
                });
            }
        };

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    File dir = new File(getCacheDir(), "extract_" + System.currentTimeMillis());
                    if (!dir.exists()) //noinspection ResultOfMethodCallIgnored
                        dir.mkdirs();
                    int count = ArchiveTool.extract(MainActivity.this, job.uri, job.name, dir, cb);
                    List<File> files = collectFilesRecursive(dir);
                    if (files.isEmpty()) throw new Exception("压缩包是空的，或者里面没有可解压的文件");
                    job.files = files;
                    job.note = "已解压 " + count + " 项";
                    job.truncated = false;
                } catch (Throwable e) {
                    job.error = message(e);
                    job.files = null;
                }
                job.converting = false;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || token != runToken) return;
                        render(true);
                    }
                });
            }
        }, "extract-job").start();
    }


    // ------------------------------------------------------------------ 批量进行
    private void buildBatchTab() {
        page.addView(brandRow(), matchWrap());
        page.addView(Ui.space(this, 20));
        page.addView(titleBlock("批量进行", "BATCH QUEUE",
                "一次处理多个文件：各自挑选目标格式，统一排队转换，完成后可全部一起保存。", Ui.ACCENT));
        page.addView(Ui.space(this, 18));

        // 添加区
        LinearLayout add = Ui.column(this);
        GradientDrawable body = Ui.roundStroke(this, Ui.ACCENT_SOFT, 20, Ui.alpha(Ui.ACCENT, 0.38f), 1.2f);
        Ui.pressable(add, body, Ui.alpha(Ui.ACCENT, 0.14f), Ui.dp(this, 20));
        add.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout ar = Ui.row(this);
        ar.addView(Ui.iconTile(this, Ui.ACCENT, Ui.CARD, 44, 22, IconView.PLUS, 22));
        LinearLayout ac = Ui.column(this);
        ac.addView(Ui.text(this, "添加文件", 14.5f, Ui.INK, 1));
        TextView asub = Ui.text(this, "可一次多选，视频、文档、压缩包混在一起也没关系", 11.5f, Ui.INK2, 0);
        asub.setLineSpacing(dp(2), 1f);
        ac.addView(asub, mm(MATCH, WRAP, 0, 5, 0, 0));
        ar.addView(ac, weight(12, 0, 8, 0));
        ar.addView(Ui.text(this, batch.size() + " 个", 11.5f, Ui.ACCENT, 1));
        add.addView(ar, matchWrap());
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickBatch();
            }
        });
        page.addView(add, matchWrap());

        if (batch.isEmpty()) {
            page.addView(Ui.space(this, 24));
            page.addView(Ui.sectionHead(this, "怎么用", "HOW IT WORKS", Ui.TEAL));
            page.addView(Ui.space(this, 12));
            LinearLayout card = Ui.card(this);
            card.setPadding(dp(16), dp(6), dp(16), dp(6));
            card.addView(stepRow("01", "添加文件", "可多选；视频、音频、图片、文档、压缩包都能放进同一批。"));
            card.addView(Ui.hairline(this));
            card.addView(stepRow("02", "为每个文件挑目标格式", "每个文件下方会列出它自己能转换的格式，点一下即可切换。"));
            card.addView(Ui.hairline(this));
            card.addView(stepRow("03", "开始批量转换", "逐个处理，完成一个显示一个结果；失败的文件会自动跳过，可以重试。"));
            card.addView(Ui.hairline(this));
            card.addView(stepRow("04", "批量下载", "点「保存全部结果」，选择文件夹，所有成品一次写入。"));
            page.addView(card, matchWrap());
            page.addView(privacyRow(), mm(MATCH, WRAP, 0, 16, 0, 0));
            addFooter();
            return;
        }

        // 统计
        int pending = 0, failed = 0, done = 0, doneFiles = 0;
        for (BatchItem it : batch) {
            if (it.state == 0) pending++;
            else if (it.state == 3) failed++;
            else if (it.state == 2) {
                done++;
                doneFiles += it.files == null ? 0 : it.files.size();
            }
        }
        final int todoCount = pending + failed;

        page.addView(Ui.space(this, 14));
        LinearLayout act = Ui.card(this);
        act.setPadding(dp(14), dp(14), dp(14), dp(14));
        String ctaLabel;
        if (batchRunning) ctaLabel = "正在批量转换…";
        else if (todoCount > 0) ctaLabel = "开始批量转换（" + todoCount + " 个）";
        else ctaLabel = "全部已转换完成";
        GlassButton go = new GlassButton(this, ctaLabel, GlassButton.PRIMARY, Ui.ACCENT);
        go.setBusy(batchRunning);
        go.setEnabled(!batchRunning && todoCount > 0);
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startBatch();
            }
        });
        act.addView(go, new LinearLayout.LayoutParams(MATCH, dp(52)));
        if (doneFiles > 0) {
            GlassButton saveAll = new GlassButton(this, "保存全部结果（" + doneFiles + " 个文件）",
                    GlassButton.SUBTLE, Ui.ACCENT);
            saveAll.setEnabled(!batchRunning);
            saveAll.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    List<File> all = new ArrayList<>();
                    for (BatchItem it : batch) {
                        if (it.state == 2 && it.files != null) all.addAll(it.files);
                    }
                    if (all.isEmpty()) {
                        toast("还没有可保存的结果");
                        return;
                    }
                    saveTree(all);
                }
            });
            act.addView(saveAll, mm(MATCH, 48, 0, 10, 0, 0));
        }
        if (!batchRunning && (done > 0 || failed > 0)) {
            StringBuilder sb = new StringBuilder();
            if (done > 0) sb.append(done).append(" 个已完成");
            if (failed > 0) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(failed).append(" 个失败，可重试");
            }
            TextView st = Ui.text(this, sb.toString(), 11.5f, Ui.INK3, 0);
            st.setGravity(Gravity.CENTER);
            act.addView(st, mm(MATCH, WRAP, 0, 10, 0, 0));
        }
        page.addView(act, matchWrap());

        // 清单
        page.addView(Ui.space(this, 24));
        LinearLayout lh = Ui.row(this);
        lh.addView(Ui.sectionHead(this, "待处理清单", "QUEUE", Ui.AMBER),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        if (!batchRunning) {
            TextView clear = Ui.smallButton(this, "清空", Ui.INK2, Ui.TINT, 14);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    batch.clear();
                    render(true);
                }
            });
            lh.addView(clear);
        }
        page.addView(lh, matchWrap());
        page.addView(Ui.space(this, 12));
        for (int i = 0; i < batch.size(); i++) {
            page.addView(batchCard(batch.get(i)), mm(MATCH, WRAP, 0, 0, 0, 12));
        }
        addFooter();
    }

    private LinearLayout stepRow(String num, String title, String sub) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(14), 0, dp(14));
        row.setGravity(Gravity.TOP);
        TextView n = Ui.mono(this, num, 12f, Ui.ACCENT);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(26), WRAP);
        np.topMargin = dp(2);
        row.addView(n, np);
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, title, 13.5f, Ui.INK, 1));
        TextView s = Ui.text(this, sub, 12f, Ui.INK2, 0);
        s.setLineSpacing(dp(2.5f), 1f);
        col.addView(s, mm(MATCH, WRAP, 0, 5, 0, 0));
        row.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
        return row;
    }

    private LinearLayout batchCard(final BatchItem it) {
        boolean known = it.kind >= 0 && it.kind < Formats.K_UNKNOWN;
        int accent = known ? accentForKind(it.kind) : Ui.INK3;
        int soft = known ? softForKind(it.kind) : Ui.TINT;
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(13), dp(14), dp(14));

        LinearLayout top = Ui.row(this);
        top.addView(Ui.iconTile(this, accent, soft, 38, 12,
                known ? iconForKind(it.kind) : IconView.UNIVERSAL, 20));
        LinearLayout tc = Ui.column(this);
        TextView n = Ui.text(this, it.name, 13.5f, Ui.INK, 1);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        tc.addView(n, matchWrap());
        String meta = (known ? Formats.KIND_NAMES[it.kind] : "未知格式")
                + (it.size >= 0 ? " · " + FileGateway.prettySize(it.size) : "");
        tc.addView(Ui.text(this, meta, 11f, Ui.INK3, 0), mm(WRAP, WRAP, 0, 4, 0, 0));
        top.addView(tc, weight(10, 0, 8, 0));

        FrameLayout rm = new FrameLayout(this);
        rm.setBackground(new RippleDrawable(ColorStateList.valueOf(Ui.alpha(Ui.INK, 0.10f)),
                Ui.round(this, Ui.TINT, 15), Ui.round(this, 0xFFFFFFFF, 15)));
        rm.setClickable(true);
        IconView x = new IconView(this, IconView.CLOSE);
        x.setColor(Ui.INK3);
        FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(dp(15), dp(15));
        xp.gravity = Gravity.CENTER;
        rm.addView(x, xp);
        rm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (batchRunning) {
                    toast("正在批量转换，请稍候再移除");
                    return;
                }
                batch.remove(it);
                render(true);
            }
        });
        top.addView(rm, new LinearLayout.LayoutParams(dp(30), dp(30)));
        card.addView(top, matchWrap());

        if (!known) {
            TextView err = Ui.text(this, "认不出这个文件的类型，请移除后换一个文件", 12f, Ui.ERROR, 0);
            err.setLineSpacing(dp(2), 1f);
            card.addView(err, mm(MATCH, WRAP, 2, 11, 2, 0));
            return card;
        }
        int[] all = Formats.targetsFor(it.kind, Formats.extOf(it.name));
        if (all.length == 0) {
            card.addView(Ui.text(this, "这个文件没有可用的目标格式", 12f, Ui.ERROR, 0),
                    mm(MATCH, WRAP, 2, 11, 2, 0));
            return card;
        }

        card.addView(Ui.space(this, 11));
        FlowLayout f = new FlowLayout(this);
        f.setGaps(dp(7), dp(7));
        for (final int t : all) {
            TextView chip = Ui.chip(this, Formats.LABELS[t], it.target == t, accent);
            chip.setTextSize(12.5f);
            chip.setPadding(dp(13), dp(8), dp(13), dp(9));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (batchRunning) {
                        toast("正在批量转换，请稍候");
                        return;
                    }
                    if (it.target == t) return;
                    it.target = t;
                    it.state = 0;
                    it.files = null;
                    it.error = null;
                    it.note = "";
                    it.progress = 0f;
                    it.msg = "";
                    render(true);
                }
            });
            f.addView(chip);
        }
        card.addView(f, matchWrap());

        if (it.state == 1) {
            TextView m = Ui.text(this, it.msg.length() > 0 ? it.msg : "正在转换", 11.5f, Ui.INK2, 0);
            m.setSingleLine(true);
            m.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(m, mm(MATCH, WRAP, 0, 11, 0, 0));
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(Math.round(it.progress * 100f));
            bar.setProgressTintList(ColorStateList.valueOf(accent));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.alpha(accent, 0.16f)));
            card.addView(bar, mm(MATCH, 8, 0, 8, 0, 0));
            batchBars.put(it, bar);
            batchMsgs.put(it, m);
        } else if (it.state == 2 && it.files != null && !it.files.isEmpty()) {
            LinearLayout box = Ui.row(this);
            box.setBackground(Ui.round(this, Ui.GREEN_SOFT, 12));
            box.setPadding(dp(10), dp(9), dp(10), dp(9));
            IconView ck = new IconView(this, IconView.CHECK);
            ck.setColor(Ui.GREEN);
            box.addView(ck, new LinearLayout.LayoutParams(dp(16), dp(16)));
            LinearLayout dc = Ui.column(this);
            dc.addView(Ui.text(this, "转换完成 · " + it.files.size() + " 个文件", 12.5f, Ui.GREEN, 1));
            String sub2 = it.note != null && it.note.length() > 0
                    ? it.note
                    : FileGateway.prettySize(it.files.get(0).length());
            TextView st = Ui.text(this, sub2, 11f, Ui.INK2, 0);
            st.setSingleLine(true);
            st.setEllipsize(TextUtils.TruncateAt.END);
            dc.addView(st, mm(MATCH, WRAP, 0, 4, 0, 0));
            box.addView(dc, weight(10, 0, 8, 0));
            final List<File> fs = it.files;
            TextView save = Ui.smallButton(this, fs.size() == 1 ? "保存" : "保存全部", accent, Ui.CARD, 12);
            save.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (fs.size() == 1) saveFile(fs.get(0));
                    else saveTree(new ArrayList<>(fs));
                }
            });
            box.addView(save);
            card.addView(box, mm(MATCH, WRAP, 0, 11, 0, 0));
        } else if (it.state == 3) {
            TextView err = Ui.text(this, (it.error != null ? it.error : "转换失败")
                    + " · 点击「开始批量转换」可重试", 12f, Ui.ERROR, 0);
            err.setLineSpacing(dp(2), 1f);
            card.addView(err, mm(MATCH, WRAP, 2, 11, 2, 0));
        }
        return card;
    }

    private void pickBatch() {
        if (batchRunning) {
            toast("正在批量转换，请稍候");
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(i, REQ_PICK_BATCH);
        } catch (Exception e) {
            toast("打不开文件选择器：" + message(e));
        }
    }

    private void addBatchUris(List<Uri> uris) {
        int added = 0, skipped = 0;
        for (Uri u : uris) {
            if (u == null) continue;
            boolean dup = false;
            for (BatchItem it : batch) {
                if (it.uri != null && it.uri.equals(u)) {
                    dup = true;
                    break;
                }
            }
            if (dup) {
                skipped++;
                continue;
            }
            BatchItem it = new BatchItem();
            it.uri = u;
            it.name = FileGateway.displayName(this, u);
            it.size = FileGateway.size(this, u);
            it.kind = Formats.detectKind(it.name);
            int[] all = it.kind >= 0 && it.kind < Formats.K_UNKNOWN
                    ? Formats.targetsFor(it.kind, Formats.extOf(it.name)) : new int[0];
            it.target = all.length > 0 ? all[0] : -1;
            batch.add(it);
            added++;
        }
        if (added == 0 && skipped > 0) toast("这些文件已经在清单里了");
        else if (skipped > 0) toast("已添加 " + added + " 个，跳过 " + skipped + " 个重复文件");
        else if (added > 0) toast("已添加 " + added + " 个文件");
        render(true);
    }

    private void startBatch() {
        if (batchRunning) return;
        final List<BatchItem> todo = new ArrayList<>();
        for (BatchItem it : batch) {
            if (it.state == 2) continue;
            boolean ok = it.kind >= 0 && it.kind < Formats.K_UNKNOWN && it.target >= 0
                    && Formats.contains(Formats.targetsFor(it.kind, Formats.extOf(it.name)), it.target);
            if (!ok) {
                it.state = 3;
                it.error = "这个文件没有可用的目标格式";
                continue;
            }
            it.state = 0;
            it.error = null;
            it.files = null;
            it.progress = 0f;
            it.msg = "";
            todo.add(it);
        }
        if (todo.isEmpty()) {
            render(true);
            toast("没有等待转换的文件");
            return;
        }
        batchRunning = true;
        final int token = ++batchToken;
        render(true);

        new Thread(new Runnable() {
            @Override
            public void run() {
                int okCount = 0;
                for (final BatchItem it : todo) {
                    if (token != batchToken || destroyed) break;
                    it.state = 1;
                    it.progress = 0f;
                    it.msg = "正在准备";
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token == batchToken && !destroyed) render(true);
                        }
                    });
                    final Progress cb = new Progress() {
                        @Override
                        public void onProgress(final float fraction, final String message) {
                            it.progress = fraction;
                            it.msg = message == null ? "" : message;
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (token != batchToken || destroyed) return;
                                    ProgressBar b = batchBars.get(it);
                                    if (b != null) b.setProgress(Math.round(fraction * 100f));
                                    TextView t = batchMsgs.get(it);
                                    if (t != null && message != null && message.length() > 0) t.setText(message);
                                }
                            });
                        }
                    };
                    try {
                        ConvertEngine.Result r = ConvertEngine.run(MainActivity.this, it.uri, it.name,
                                it.target, new Formats.Options(), cb);
                        it.files = new ArrayList<>(r.files);
                        it.note = r.note == null ? "" : r.note;
                        it.truncated = r.truncated;
                        it.state = 2;
                        it.error = null;
                        okCount++;
                    } catch (Throwable e) {
                        it.state = 3;
                        it.error = message(e);
                        it.files = null;
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token == batchToken && !destroyed) render(true);
                        }
                    });
                }
                final int ok = okCount;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (token != batchToken) return;
                        batchRunning = false;
                        if (destroyed) return;
                        render(true);
                        toast("批量转换完成：" + ok + " 个成功");
                    }
                });
            }
        }, "batch-job").start();
    }


    // ------------------------------------------------------------------ 选文件 / 保存回调
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQ_PICK) {
            Uri u = data.getData();
            if (u == null || pickJob == null) return;
            acceptPicked(pickJob, u);
        } else if (requestCode == REQ_PICK_BATCH) {
            List<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    ClipData.Item item = clip.getItemAt(i);
                    if (item != null && item.getUri() != null) uris.add(item.getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (uris.isEmpty()) {
                toast("没有选中文件");
                return;
            }
            for (Uri u : uris) {
                try {
                    getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) { }
            }
            addBatchUris(uris);
        } else if (requestCode == REQ_SAVE) {
            final Uri dst = data.getData();
            final File f = pendingSaveFile;
            pendingSaveFile = null;
            if (dst == null || f == null) return;
            toast("正在保存…");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        copyToUri(f, dst);
                        final String n = FileGateway.displayName(MainActivity.this, dst);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed) toast("已保存：" + (n == null ? f.getName() : n));
                            }
                        });
                    } catch (final Throwable e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed) toast("保存失败：" + message(e));
                            }
                        });
                    }
                }
            }, "save-file").start();
        } else if (requestCode == REQ_SAVE_TREE) {
            final Uri tree = data.getData();
            final List<File> files = pendingTreeFiles;
            pendingTreeFiles = null;
            if (tree == null || files == null || files.isEmpty()) return;
            try {
                getContentResolver().takePersistableUriPermission(tree,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) { }
            toast("正在保存 " + files.size() + " 个文件…");
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        final int n = copyTreeToTree(tree, files);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed) toast("已保存 " + n + " 个文件");
                            }
                        });
                    } catch (final Throwable e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!destroyed) toast("保存失败：" + message(e));
                            }
                        });
                    }
                }
            }, "save-tree").start();
        }
    }

    private void acceptPicked(final Job job, Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { }
        String name = FileGateway.displayName(this, uri);
        if (name == null || name.length() == 0) name = "未命名文件";
        job.uri = uri;
        job.name = name;
        job.size = FileGateway.size(this, uri);
        job.files = null;
        job.error = null;
        job.note = "";
        job.truncated = false;
        job.progress = 0f;
        job.progressMsg = "";
        job.doneTitle = "转换完成";
        job.target = -1;
        job.opt = new Formats.Options();

        int detected = Formats.detectKind(name);
        int kind;
        if (job.fixedKind >= 0) {
            kind = job.fixedKind;
            if (detected != job.fixedKind) {
                job.kind = kind;
                job.error = "这里需要" + Formats.KIND_NAMES[kind] + "文件，而你选的是「" + name + "」";
                render(true);
                return;
            }
        } else {
            kind = detected;
        }
        job.kind = kind;
        if (kind < 0 || kind >= Formats.K_UNKNOWN) {
            job.error = "暂时认不出这个文件的类型，换一个文件试试";
            render(true);
            return;
        }
        int[] all = Formats.targetsFor(kind, Formats.extOf(name));
        List<Integer> picked = new ArrayList<>();
        for (int t : all) {
            if (job.allowed == null || Formats.contains(job.allowed, t)) picked.add(t);
        }
        if (picked.isEmpty()) {
            job.error = "这个文件没有可转换的目标格式，换一个文件试试";
            render(true);
            return;
        }
        job.target = picked.get(0);
        render(true);
    }

    // ------------------------------------------------------------------ 保存
    private void saveFile(File f) {
        if (f == null || !f.exists()) {
            toast("文件不存在，可能已被清理");
            return;
        }
        pendingSaveFile = f;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(FileGateway.mimeOf(f.getName()));
        i.putExtra(Intent.EXTRA_TITLE, f.getName());
        try {
            startActivityForResult(i, REQ_SAVE);
        } catch (Exception e) {
            pendingSaveFile = null;
            toast("打不开保存界面：" + message(e));
        }
    }

    private void saveTree(List<File> files) {
        if (files == null || files.isEmpty()) {
            toast("没有可保存的文件");
            return;
        }
        pendingTreeFiles = new ArrayList<>(files);
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        try {
            startActivityForResult(i, REQ_SAVE_TREE);
        } catch (Exception e) {
            pendingTreeFiles = null;
            toast("打不开文件夹选择器：" + message(e));
        }
    }

    private void copyToUri(File src, Uri dst) throws Exception {
        OutputStream os = getContentResolver().openOutputStream(dst);
        if (os == null) throw new Exception("无法写入所选位置");
        FileInputStream in = new FileInputStream(src);
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.flush();
        } finally {
            try { in.close(); } catch (Exception ignored) { }
            try { os.close(); } catch (Exception ignored) { }
        }
    }

    private int copyTreeToTree(Uri treeUri, List<File> files) throws Exception {
        String rootId = DocumentsContract.getTreeDocumentId(treeUri);
        Uri rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId);
        ContentResolver cr = getContentResolver();
        int count = 0;
        for (File f : files) {
            if (f == null || !f.exists()) continue;
            String name = f.getName();
            String mime = FileGateway.mimeOf(name);
            Uri doc = DocumentsContract.createDocument(cr, rootUri, mime, name);
            int suffix = 0;
            while (doc == null && suffix < 50) {
                suffix++;
                int dot = name.lastIndexOf('.');
                String alt = dot > 0 ? name.substring(0, dot) + "_" + suffix + name.substring(dot)
                        : name + "_" + suffix;
                doc = DocumentsContract.createDocument(cr, rootUri, mime, alt);
            }
            if (doc == null) continue;
            copyToUri(f, doc);
            count++;
        }
        return count;
    }

    private static List<File> collectFilesRecursive(File dir) {
        List<File> out = new ArrayList<>();
        if (dir == null) return out;
        File[] cs = dir.listFiles();
        if (cs == null) return out;
        for (File c : cs) {
            if (c.isDirectory()) out.addAll(collectFilesRecursive(c));
            else out.add(c);
        }
        return out;
    }


    // ------------------------------------------------------------------ 应用中心
    private void buildAppsHome() {
        page.addView(brandRow(), matchWrap());
        page.addView(Ui.space(this, 20));
        page.addView(titleBlock("应用中心", "HUB", "关于格式大师、设置与支持。所有功能都在本机完成。", Ui.VIOLET));
        page.addView(Ui.space(this, 18));

        LinearLayout hero = Ui.clickableCard(this, Ui.ACCENT, 22);
        hero.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout hr = Ui.row(this);
        hr.addView(Ui.appIcon(this, R.mipmap.ic_launcher, 62, 15));
        LinearLayout hc = Ui.column(this);
        hc.addView(Ui.serif(this, "格式大师", 20f, Ui.INK, true));
        hc.addView(Ui.mono(this, "FORMAT MASTER · v" + VERSION, 9f, Ui.INK3),
                mm(WRAP, WRAP, 0, 4, 0, 0));
        hc.addView(Ui.text(this, "CM程沐 独立开发 · 完全离线", 12f, Ui.INK2, 0),
                mm(WRAP, WRAP, 0, 5, 0, 0));
        hr.addView(hc, weight(13, 0, 8, 0));
        IconView chev = new IconView(this, IconView.CHEVRON);
        chev.setColor(Ui.INK3);
        hr.addView(chev, new LinearLayout.LayoutParams(dp(16), dp(16)));
        hero.addView(hr, matchWrap());
        FlowLayout tags = new FlowLayout(this);
        tags.setGaps(dp(7), dp(7));
        tags.addView(Ui.tag(this, Formats.COUNT + " 种格式", Ui.ACCENT, Ui.ACCENT_SOFT));
        tags.addView(Ui.tag(this, MODE_COUNT + " 个工具", Ui.AMBER, Ui.AMBER_SOFT));
        tags.addView(Ui.tag(this, "v" + VERSION, Ui.GREEN, Ui.GREEN_SOFT));
        hero.addView(tags, mm(WRAP, WRAP, 0, 14, 0, 0));
        hero.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppPage(APP_ABOUT);
            }
        });
        page.addView(hero, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "更多", "MORE", Ui.ACCENT));
        page.addView(Ui.space(this, 12));

        LinearLayout list = Ui.card(this);
        list.setPadding(dp(4), dp(4), dp(4), dp(4));
        list.addView(appRow(IconView.INFO, Ui.ACCENT, Ui.ACCENT_SOFT, "关于我们",
                "CM程沐 独立开发 · 耗时一周", APP_ABOUT));
        list.addView(Ui.hairline(this));
        list.addView(appRow(IconView.HEART, Ui.AMBER, Ui.AMBER_SOFT, "赞助我们",
                "支持我们继续更新", APP_SPONSOR));
        list.addView(Ui.hairline(this));
        list.addView(appRow(IconView.SETTINGS, Ui.VIOLET, Ui.VIOLET_SOFT, "设置",
                "深色模式 · 功能排序", APP_SETTINGS));
        list.addView(Ui.hairline(this));
        list.addView(appRow(IconView.GUIDE, Ui.TEAL, Ui.TEAL_SOFT, "使用指南",
                "每个工具怎么用", APP_GUIDE));
        list.addView(Ui.hairline(this));
        list.addView(appRow(IconView.LICENSE, Ui.VIOLET, Ui.VIOLET_SOFT, "开源协议",
                "开源项目 · 禁止商用牟利", APP_LICENSE));
        list.addView(Ui.hairline(this));
        list.addView(appRow(IconView.TRASH, Ui.GREEN, Ui.GREEN_SOFT, "清理缓存",
                "释放转换产生的临时文件", APP_CACHE));
        page.addView(list, matchWrap());

        page.addView(Ui.space(this, 18));
        page.addView(privacyRow(), matchWrap());
        page.addView(Ui.space(this, 10));
        addFooter();
    }

    private LinearLayout appRow(int icon, int accent, int soft, String title, String sub, final int target) {
        LinearLayout r = Ui.row(this);
        r.setPadding(dp(12), dp(12), dp(10), dp(12));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(Ui.alpha(accent, 0.10f)),
                null, Ui.round(this, 0xFFFFFFFF, 14)));
        r.setClickable(true);
        r.setFocusable(true);
        r.addView(Ui.iconTile(this, accent, soft, 38, 12, icon, 19));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, title, 14.5f, Ui.INK, 1));
        col.addView(Ui.text(this, sub, 11.5f, Ui.INK2, 0), mm(WRAP, WRAP, 0, 4, 0, 0));
        r.addView(col, weight(12, 0, 8, 0));
        IconView chev = new IconView(this, IconView.CHEVRON);
        chev.setColor(Ui.alpha(Ui.INK3, 0.8f));
        r.addView(chev, new LinearLayout.LayoutParams(dp(16), dp(16)));
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppPage(target);
            }
        });
        return r;
    }

    private void openAppPage(int p) {
        appPage = p;
        if (p == APP_CACHE) cacheNote = "";
        render(false);
    }

    private void buildAppSub() {
        switch (appPage) {
            case APP_ABOUT: buildAbout(); break;
            case APP_SPONSOR: buildSponsor(); break;
            case APP_SETTINGS: buildSettings(); break;
            case APP_GUIDE: buildGuide(); break;
            case APP_CACHE: buildCache(); break;
            case APP_LICENSE: buildLicense(); break;
            default: buildAppsHome(); break;
        }
    }

    private void addSubHeader(String zh, String en, String sub, int accent) {
        page.addView(backBar(new Runnable() {
            @Override
            public void run() {
                appPage = APP_HOME;
                render(false);
            }
        }), matchWrap());
        page.addView(Ui.space(this, 12));
        LinearLayout tb = Ui.column(this);
        LinearLayout tr = Ui.row(this);
        tr.addView(Ui.serif(this, zh, 24f, Ui.INK, true));
        TextView e = Ui.mono(this, en, 9f, accent);
        e.setLetterSpacing(0.14f);
        tr.addView(e, mm(WRAP, WRAP, 10, 4, 0, 0));
        tb.addView(tr);
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.text(this, sub, 12.5f, Ui.INK2, 0);
            s.setLineSpacing(dp(3), 1f);
            tb.addView(s, mm(MATCH, WRAP, 0, 7, 0, 0));
        }
        page.addView(tb);
        page.addView(Ui.space(this, 16));
    }

    private TextView para(String s, float size, int color) {
        TextView t = Ui.text(this, s, size, color, 0);
        t.setLineSpacing(dp(5), 1f);
        return t;
    }

    private LinearLayout kvRow(String k, String v) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, dp(11), 0, dp(11));
        r.addView(Ui.text(this, k, 12.5f, Ui.INK2, 0), new LinearLayout.LayoutParams(0, WRAP, 0.8f));
        TextView vt = Ui.text(this, v, 12.5f, Ui.INK, 1);
        vt.setGravity(Gravity.END);
        r.addView(vt, new LinearLayout.LayoutParams(0, WRAP, 1.5f));
        return r;
    }

    // ------------------------------------------------------------------ 关于我们
    private void buildAbout() {
        addSubHeader("关于我们", "ABOUT", null, Ui.ACCENT);

        LinearLayout top = Ui.card(this);
        top.setPadding(dp(18), dp(22), dp(18), dp(20));
        top.setGravity(Gravity.CENTER_HORIZONTAL);
        top.addView(Ui.appIcon(this, R.mipmap.ic_launcher, 86, 21));
        top.addView(Ui.serif(this, "格式大师", 26f, Ui.INK, true), mm(WRAP, WRAP, 0, 15, 0, 0));
        TextView en = Ui.mono(this, "FORMAT MASTER · VERSION " + VERSION, 9.5f, Ui.INK3);
        en.setLetterSpacing(0.14f);
        top.addView(en, mm(WRAP, WRAP, 0, 8, 0, 0));
        FlowLayout tags = new FlowLayout(this);
        tags.setGaps(dp(7), dp(7));
        tags.addView(Ui.tag(this, "独立开发", Ui.ACCENT, Ui.ACCENT_SOFT));
        tags.addView(Ui.tag(this, "耗时一周", Ui.AMBER, Ui.AMBER_SOFT));
        tags.addView(Ui.tag(this, "完全离线", Ui.GREEN, Ui.GREEN_SOFT));
        tags.addView(Ui.tag(this, "开源项目", Ui.TEAL, Ui.TEAL_SOFT));
        tags.addView(Ui.tag(this, "禁止商用", Ui.ERROR, Ui.alpha(Ui.ERROR, 0.12f)));
        top.addView(tags, mm(WRAP, WRAP, 0, 14, 0, 0));
        page.addView(top, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "开发故事", "STORY", Ui.ACCENT));
        page.addView(Ui.space(this, 11));
        LinearLayout story = Ui.card(this);
        story.setPadding(dp(16), dp(15), dp(16), dp(15));
        story.addView(para("格式大师由 CM程沐 独立开发——从需求、界面、转换引擎到每一枚图标，前后耗时一周完成。", 13.5f, Ui.INK));
        story.addView(Ui.space(this, 12));
        story.addView(para("做它的原因很朴素：生活里总有些「格式不对」的小麻烦——视频只想听声音、图片需要换个体积更小的格式、文档要换一种打开方式、压缩包得换个包法……与其装一堆带广告、要联网、动辄收费的工具，不如把二十多种常用转换收进一个干净的本机应用里。", 13.5f, Ui.INK2));
        story.addView(Ui.space(this, 12));
        story.addView(para("所有转换都在你的手机里完成：不联网、不上传，也没有开屏广告。", 13.5f, Ui.INK2));
        page.addView(story, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "应用信息", "INFO", Ui.VIOLET));
        page.addView(Ui.space(this, 11));
        LinearLayout info = Ui.card(this);
        info.setPadding(dp(16), dp(4), dp(16), dp(4));
        info.addView(kvRow("应用名称", "格式大师"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("版本号", "v" + VERSION + " · build " + BUILD_NO));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("开发者", "CM程沐（独立开发）"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("开发耗时", "一周"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("目标格式", Formats.COUNT + " 种 · 覆盖 7 类文件"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("工具数量", MODE_COUNT + " 个 + 通用转换"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("网络权限", "无 · 纯本地处理"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("开源协议", "开源项目 · 禁止商用牟利"));
        info.addView(Ui.hairline(this));
        info.addView(kvRow("支持系统", "Android 8.0 及以上"));
        page.addView(info, matchWrap());

        page.addView(Ui.space(this, 20));
        LinearLayout note = Ui.column(this);
        note.setBackground(Ui.round(this, Ui.TINT, 18));
        note.setPadding(dp(16), dp(14), dp(16), dp(14));
        note.addView(para("格式大师在开源协议下公开源码：欢迎拿去学习、自用和改进，但禁止商用，也禁止任何形式用它牟利（详见「应用中心 → 开源协议」）。", 12.5f, Ui.INK2));
        note.addView(Ui.space(this, 8));
        note.addView(para("谢谢每一个愿意把手机里的文件交给它的人。如果它替你省下了几分钟，欢迎去「赞助我们」看看。", 12.5f, Ui.INK2));
        page.addView(note, matchWrap());
        page.addView(Ui.space(this, 10));
        addFooter();
    }

    // ------------------------------------------------------------------ 赞助我们
    private void buildSponsor() {
        addSubHeader("赞助我们", "SUPPORT", null, Ui.AMBER);

        FrameLayout hero = new FrameLayout(this);
        hero.addView(new HeroBackdrop(this), new FrameLayout.LayoutParams(MATCH, MATCH));
        IconView mark = new IconView(this, IconView.HEART);
        mark.setColor(Ui.alpha(0xFFFFFFFF, 0.18f));
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(dp(112), dp(112));
        mp.gravity = Gravity.BOTTOM | Gravity.END;
        mp.setMargins(0, 0, dp(8), dp(2));
        hero.addView(mark, mp);
        LinearLayout inner = Ui.column(this);
        inner.setPadding(dp(20), dp(20), dp(20), dp(20));
        TextView over = Ui.label(this, "SUPPORT · 赞助作者", Ui.alpha(0xFFFFFFFF, 0.86f));
        over.setLetterSpacing(0.16f);
        inner.addView(over);
        inner.addView(Ui.serif(this, "如果它帮到了你", 24f, 0xFFFFFFFF, true), mm(WRAP, WRAP, 0, 11, 0, 0));
        TextView hs = Ui.text(this, "欢迎赞助我们，让它能一直更新下去", 12.5f, Ui.alpha(0xFFFFFFFF, 0.86f), 0);
        inner.addView(hs, mm(WRAP, WRAP, 0, 8, 0, 0));
        hero.addView(inner, new FrameLayout.LayoutParams(MATCH, WRAP));
        page.addView(hero, new LinearLayout.LayoutParams(MATCH, dp(160)));

        page.addView(Ui.space(this, 20));
        LinearLayout body = Ui.card(this);
        body.setPadding(dp(16), dp(15), dp(16), dp(15));
        body.addView(para("做这个应用，我们也花费了一些资源：一整周的开发时间、反复测试折腾的精力，以及后续持续维护、适配新系统所要投入的成本。", 13.5f, Ui.INK));
        body.addView(Ui.space(this, 12));
        body.addView(para("格式大师免费开源，没有广告、会员和付费功能，所有转换都在本机完成。我们希望能把它一直做下去，为更多的人带来便利——如果你觉得它好用，欢迎扫码赞赏，金额随意，心意最重要。", 13.5f, Ui.INK2));
        body.addView(Ui.space(this, 12));
        body.addView(para("赞赏完全自愿：不赞赏也照常使用全部功能。", 12.5f, Ui.INK3));
        page.addView(body, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "扫码赞赏", "REWARD CODE", Ui.AMBER));
        page.addView(Ui.space(this, 11));

        LinearLayout qrCard = Ui.card(this);
        qrCard.setPadding(dp(16), dp(18), dp(16), dp(16));
        qrCard.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView qr = new ImageView(this);
        qr.setImageResource(R.drawable.reward_qr);
        qr.setScaleType(ImageView.ScaleType.CENTER_CROP);
        qr.setBackground(Ui.round(this, 0xFF1F1F1F, 20));
        qr.setClipToOutline(true);
        qr.setContentDescription("程沐的赞赏码");
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int qrSize = Math.min(screenW - dp(40) - dp(32), dp(330));
        qrCard.addView(qr, new LinearLayout.LayoutParams(qrSize, qrSize));

        TextView cap = Ui.text(this, "程沐 的赞赏码\n微信扫一扫，或保存后从相册识别", 12.5f, Ui.INK2, 0);
        cap.setGravity(Gravity.CENTER);
        cap.setLineSpacing(dp(3), 1f);
        qrCard.addView(cap, mm(MATCH, WRAP, 0, 14, 0, 0));

        GlassButton saveQr = new GlassButton(this, "保存赞赏码", GlassButton.SUBTLE, Ui.AMBER);
        saveQr.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveRewardQr();
            }
        });
        qrCard.addView(saveQr, mm(MATCH, 46, 0, 15, 0, 0));

        GlassButton share = new GlassButton(this, "分享给朋友", GlassButton.PRIMARY, Ui.ACCENT);
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareApp();
            }
        });
        qrCard.addView(share, mm(MATCH, 52, 0, 10, 0, 0));

        TextView thx = Ui.text(this, "感谢你的每一份支持 · CM程沐", 11.5f, Ui.INK3, 0);
        thx.setGravity(Gravity.CENTER);
        qrCard.addView(thx, mm(MATCH, WRAP, 0, 11, 0, 0));
        page.addView(qrCard, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "你的支持会用在", "USAGE", Ui.AMBER));
        page.addView(Ui.space(this, 11));
        LinearLayout use = Ui.card(this);
        use.setPadding(dp(15), dp(4), dp(15), dp(4));
        use.addView(itemRow(IconView.UP, Ui.ACCENT, Ui.ACCENT_SOFT, "持续更新", "新增可转换格式、适配新系统与新设备"));
        use.addView(Ui.hairline(this));
        use.addView(itemRow(IconView.SETTINGS, Ui.VIOLET, Ui.VIOLET_SOFT, "设备测试", "在不同机型上验证转换结果的兼容性"));
        use.addView(Ui.hairline(this));
        use.addView(itemRow(IconView.LOCK, Ui.GREEN, Ui.GREEN_SOFT, "保持纯粹", "坚持无广告、不联网、不开会员"));
        page.addView(use, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "其它支持方式", "MORE WAYS", Ui.TEAL));
        page.addView(Ui.space(this, 11));
        LinearLayout how = Ui.card(this);
        how.setPadding(dp(15), dp(4), dp(15), dp(4));
        how.addView(itemRow(IconView.SHARE, Ui.ACCENT, Ui.ACCENT_SOFT, "把格式大师分享给身边的人", "让更多人少折腾一次格式转换。"));
        how.addView(Ui.hairline(this));
        how.addView(itemRow(IconView.HEART, Ui.AMBER, Ui.AMBER_SOFT, "在应用商店留下一句评价", "真实的反馈是继续更新的动力。"));
        how.addView(Ui.hairline(this));
        how.addView(itemRow(IconView.GUIDE, Ui.VIOLET, Ui.VIOLET_SOFT, "反馈想要的新格式或发现的 Bug", "告诉 CM程沐，后续版本优先安排。"));
        page.addView(how, matchWrap());
        page.addView(Ui.space(this, 8));
        addFooter();
    }

    private void saveRewardQr() {
        try {
            File out = new File(getCacheDir(), "格式大师-赞赏码.jpg");
            InputStream in = getResources().openRawResource(R.drawable.reward_qr);
            try {
                FileOutputStream fos = new FileOutputStream(out);
                try {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.flush();
                } finally {
                    try { fos.close(); } catch (Exception ignored) { }
                }
            } finally {
                try { in.close(); } catch (Exception ignored) { }
            }
            saveFile(out);
        } catch (Exception e) {
            toast("保存失败：" + message(e));
        }
    }

    // ------------------------------------------------------------------ 开源协议
    private void buildLicense() {
        addSubHeader("开源协议", "LICENSE", "格式大师是开源项目：开放源码，欢迎学习、自用与改进；禁止商用，禁止任何形式用它牟利。", Ui.VIOLET);

        LinearLayout head = Ui.card(this);
        head.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView en = Ui.mono(this, "FORMAT MASTER OPEN SOURCE LICENSE · 1.0", 9.5f, Ui.VIOLET);
        head.addView(en);
        head.addView(Ui.serif(this, "格式大师开源许可协议", 18f, Ui.INK, true), mm(WRAP, WRAP, 0, 8, 0, 0));
        head.addView(para("本协议适用于「格式大师（Format Master）」的全部源码、安装包、图标、界面与文档，版权所有 © CM程沐。完整协议全文随源码根目录的 LICENSE 文件一并发布。", 12.5f, Ui.INK2), mm(MATCH, WRAP, 0, 9, 0, 0));
        FlowLayout tags = new FlowLayout(this);
        tags.setGaps(dp(7), dp(7));
        tags.addView(Ui.tag(this, "开源项目", Ui.ACCENT, Ui.ACCENT_SOFT));
        tags.addView(Ui.tag(this, "禁止商用", Ui.ERROR, Ui.alpha(Ui.ERROR, 0.12f)));
        tags.addView(Ui.tag(this, "禁止牟利", Ui.AMBER, Ui.AMBER_SOFT));
        tags.addView(Ui.tag(this, "保留署名", Ui.TEAL, Ui.TEAL_SOFT));
        head.addView(tags, mm(WRAP, WRAP, 0, 13, 0, 0));
        page.addView(head, matchWrap());

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "项目性质", "OPEN SOURCE", Ui.ACCENT));
        page.addView(Ui.space(this, 11));
        LinearLayout nature = Ui.card(this);
        nature.setPadding(dp(16), dp(15), dp(16), dp(15));
        nature.addView(para("格式大师是 CM程沐 独立开发并公开源码的开源项目。源码托管在公开的开源仓库中，任何人无需付费即可查看、下载与学习。", 13f, Ui.INK));
        nature.addView(Ui.space(this, 10));
        nature.addView(para("开源不等于可以随意使用：本项目在开放学习、自用与改进的同时，对商业用途和任何形式的牟利行为作出严格限制。使用、复制、修改或分发本项目，即视为已阅读并同意本协议。", 13f, Ui.INK2));
        page.addView(nature, matchWrap());

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "你可以", "ALLOWED", Ui.GREEN));
        page.addView(Ui.space(this, 11));
        LinearLayout ok = Ui.card(this);
        ok.setPadding(dp(15), dp(4), dp(15), dp(4));
        ok.addView(itemRow(IconView.CHECK, Ui.GREEN, Ui.GREEN_SOFT, "个人学习与研究", "阅读源码、学习实现思路，或用于课程、实验等非商业场景。"));
        ok.addView(Ui.hairline(this));
        ok.addView(itemRow(IconView.CHECK, Ui.GREEN, Ui.GREEN_SOFT, "自用与修改", "装在自己的手机上使用；也可以修改源码，做出只供自己使用的版本。"));
        ok.addView(Ui.hairline(this));
        ok.addView(itemRow(IconView.CHECK, Ui.GREEN, Ui.GREEN_SOFT, "非商业分享", "把原版或修改后的版本免费分享给朋友，须保留作者署名与本协议。"));
        page.addView(ok, matchWrap());

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "严格禁止", "FORBIDDEN", Ui.ERROR));
        page.addView(Ui.space(this, 11));
        int errSoft = Ui.alpha(Ui.ERROR, 0.12f);
        LinearLayout no = Ui.card(this);
        no.setPadding(dp(15), dp(4), dp(15), dp(4));
        no.addView(itemRow(IconView.CLOSE, Ui.ERROR, errSoft, "禁止商用", "不得将本项目及其源码、安装包、衍生版本用于任何商业用途，包括公司或团队内部的经营性使用。"));
        no.addView(Ui.hairline(this));
        no.addView(itemRow(IconView.CLOSE, Ui.ERROR, errSoft, "禁止任何形式牟利", "不得收费售卖、付费下载、内购解锁、投放广告、打包捆绑收费、以本项目做付费服务或引流变现、预装进加价设备等任何直接或间接获利行为。"));
        no.addView(Ui.hairline(this));
        no.addView(itemRow(IconView.CLOSE, Ui.ERROR, errSoft, "禁止去掉署名", "不得删除、遮挡或篡改「CM程沐」作者署名、版权声明与开源协议。"));
        no.addView(Ui.hairline(this));
        no.addView(itemRow(IconView.CLOSE, Ui.ERROR, errSoft, "禁止冒名与误导", "不得改个名字就冒充原创发布，也不得暗示作者为你的产品背书。"));
        page.addView(no, matchWrap());

        TextView warn = Ui.text(this, "以上禁令同样适用于修改后的衍生版本；二次分发时不得用其它许可替换本协议。", 11.5f, Ui.INK3, 0);
        warn.setLineSpacing(dp(3), 1f);
        page.addView(warn, mm(MATCH, WRAP, 4, 10, 4, 0));

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "分发与署名", "REDISTRIBUTE", Ui.TEAL));
        page.addView(Ui.space(this, 11));
        LinearLayout dist = Ui.card(this);
        dist.setPadding(dp(16), dp(15), dp(16), dp(15));
        dist.addView(para("允许在非商业前提下转载、搬运或二次分发本项目的安装包与源码，但必须同时做到：保留完整的本协议文本与版权声明、注明原作者 CM程沐 及项目名称「格式大师」、附上源码出处、不删除或修改协议内容。", 13f, Ui.INK2));
        page.addView(dist, matchWrap());

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "免责声明", "DISCLAIMER", Ui.VIOLET));
        page.addView(Ui.space(this, 11));
        LinearLayout disc = Ui.card(this);
        disc.setPadding(dp(16), dp(15), dp(16), dp(15));
        disc.addView(para("本项目按「现状」提供，不对转换结果的准确性、完整性或适用性作任何明示或默示的担保。文件转换与保存存在数据损坏或丢失的可能，请自行保留原始文件；因使用或无法使用本项目造成的任何直接或间接损失，由使用者自行承担。", 13f, Ui.INK2));
        page.addView(disc, matchWrap());

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "侵权追究", "ENFORCEMENT", Ui.ERROR));
        page.addView(Ui.space(this, 11));
        LinearLayout enf = Ui.card(this);
        enf.setPadding(dp(16), dp(15), dp(16), dp(15));
        enf.addView(para("任何违反本协议的行为均构成对作者合法权益的侵害。作者保留追究法律责任的权利，包括要求停止侵权、下架相关应用或内容、公开道歉以及赔偿损失。", 13f, Ui.INK2));
        page.addView(enf, matchWrap());

        page.addView(Ui.space(this, 18));
        TextView sign = Ui.text(this, "格式大师开源许可协议 1.0 · 版权所有 © CM程沐", 11.5f, Ui.INK3, 0);
        sign.setGravity(Gravity.CENTER);
        page.addView(sign, mm(MATCH, WRAP, 0, 0, 0, 0));
        page.addView(Ui.space(this, 8));
        addFooter();
    }

    private void shareApp() {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, "我在用「格式大师」——一个免费开源、完全离线、没有广告的格式转换工具：视频转音频、音频配纯黑幕视频、图片 PDF 文档表格压缩包都能转，推荐你也试试。作者 CM程沐。");
            startActivity(Intent.createChooser(i, "分享格式大师"));
        } catch (Exception e) {
            toast(message(e));
        }
    }

    private LinearLayout itemRow(int icon, int accent, int soft, String title, String sub) {
        LinearLayout r = Ui.row(this);
        r.setPadding(0, dp(12), 0, dp(12));
        r.addView(Ui.iconTile(this, accent, soft, 36, 11, icon, 18));
        LinearLayout c = Ui.column(this);
        c.addView(Ui.text(this, title, 13.5f, Ui.INK, 1));
        TextView s = Ui.text(this, sub, 11.5f, Ui.INK2, 0);
        s.setLineSpacing(dp(2), 1f);
        c.addView(s, mm(MATCH, WRAP, 0, 4, 0, 0));
        r.addView(c, weight(11, 0, 0, 0));
        return r;
    }

    // ------------------------------------------------------------------ 设置
    private void buildSettings() {
        addSubHeader("设置", "SETTINGS", "外观与首页工具排序。", Ui.VIOLET);

        page.addView(Ui.sectionHead(this, "外观", "APPEARANCE", Ui.ACCENT));
        page.addView(Ui.space(this, 10));
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        LinearLayout row = Ui.row(this);
        row.addView(Ui.iconTile(this, Ui.ACCENT, Ui.ACCENT_SOFT, 38, 12,
                Ui.dark ? IconView.MOON : IconView.SUN, 19));
        LinearLayout col = Ui.column(this);
        col.addView(Ui.text(this, "深色模式", 14.5f, Ui.INK, 1));
        TextView ds = Ui.text(this, "低光环境下更护眼，界面切换为深色墨纸", 11.5f, Ui.INK2, 0);
        ds.setLineSpacing(dp(2), 1f);
        col.addView(ds, mm(MATCH, WRAP, 0, 4, 0, 0));
        row.addView(col, weight(12, 0, 8, 0));
        Toggle tg = new Toggle(this);
        tg.setChecked(Ui.dark, false);
        tg.setListener(new Toggle.Listener() {
            @Override
            public void onToggle(boolean on) {
                if (on == Ui.dark) return;
                Prefs.setDark(MainActivity.this, on);
                Ui.apply(on);
                render(false);
            }
        });
        row.addView(tg);
        card.addView(row);
        page.addView(card, matchWrap());

        page.addView(Ui.space(this, 22));
        page.addView(Ui.sectionHead(this, "功能排序", "ORDER", Ui.AMBER));
        page.addView(Ui.space(this, 10));
        LinearLayout oc = Ui.card(this);
        oc.setPadding(dp(14), dp(12), dp(14), dp(14));
        oc.addView(para("调整「转换」首页里各个工具的顺序——排在前面的工具会优先出现在最上方。", 12f, Ui.INK2));
        oc.addView(Ui.space(this, 8));
        for (int i = 0; i < order.size(); i++) {
            final int pos = i;
            final int mode = order.get(i);
            oc.addView(Ui.hairline(this));
            LinearLayout srow = Ui.row(this);
            srow.setPadding(0, dp(9), 0, dp(9));
            srow.addView(Ui.mono(this, String.format(Locale.ROOT, "%02d", i + 1), 11f, Ui.INK3),
                    new LinearLayout.LayoutParams(dp(24), WRAP));
            srow.addView(Ui.iconTile(this, accentOf(mode), softOf(mode), 32, 10, MODE_ICONS[mode], 17));
            srow.addView(Ui.text(this, MODE_TITLES[mode], 14f, Ui.INK, 1), weight(10, 0, 6, 0));
            View up = orderBtn(IconView.UP, pos > 0, new Runnable() {
                @Override
                public void run() {
                    if (pos <= 0) return;
                    Integer a = order.get(pos - 1);
                    order.set(pos - 1, order.get(pos));
                    order.set(pos, a);
                    Prefs.saveOrder(MainActivity.this, order);
                    render(true);
                }
            });
            srow.addView(up, new LinearLayout.LayoutParams(dp(34), dp(32)));
            View sp = new View(this);
            srow.addView(sp, new LinearLayout.LayoutParams(dp(6), 1));
            View down = orderBtn(IconView.DOWN, pos < order.size() - 1, new Runnable() {
                @Override
                public void run() {
                    if (pos >= order.size() - 1) return;
                    Integer a = order.get(pos + 1);
                    order.set(pos + 1, order.get(pos));
                    order.set(pos, a);
                    Prefs.saveOrder(MainActivity.this, order);
                    render(true);
                }
            });
            srow.addView(down, new LinearLayout.LayoutParams(dp(34), dp(32)));
            oc.addView(srow, matchWrap());
        }
        oc.addView(Ui.hairline(this));
        LinearLayout rst = Ui.row(this);
        rst.setPadding(0, dp(12), 0, 0);
        rst.addView(Ui.text(this, "排序会立即生效，可在「转换」首页查看。", 11f, Ui.INK3, 0),
                new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView rb = Ui.smallButton(this, "恢复默认", Ui.INK2, Ui.TINT, 13);
        rb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                order.clear();
                for (int k = 0; k < MODE_COUNT; k++) order.add(k);
                Prefs.saveOrder(MainActivity.this, order);
                render(true);
                toast("已恢复默认顺序");
            }
        });
        rst.addView(rb);
        oc.addView(rst, matchWrap());
        page.addView(oc, matchWrap());

        page.addView(Ui.space(this, 22));
        LinearLayout ac = Ui.clickableCard(this, Ui.ACCENT, 18);
        ac.setPadding(dp(14), dp(13), dp(14), dp(13));
        LinearLayout ar = Ui.row(this);
        ar.addView(Ui.iconTile(this, Ui.ACCENT, Ui.ACCENT_SOFT, 36, 11, IconView.INFO, 18));
        LinearLayout ax = Ui.column(this);
        ax.addView(Ui.text(this, "关于格式大师", 14f, Ui.INK, 1));
        ax.addView(Ui.text(this, "CM程沐 独立开发 · 耗时一周", 11.5f, Ui.INK2, 0), mm(WRAP, WRAP, 0, 4, 0, 0));
        ar.addView(ax, weight(11, 0, 8, 0));
        ar.addView(Ui.mono(this, "v" + VERSION, 10.5f, Ui.INK3));
        ac.addView(ar, matchWrap());
        ac.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                appPage = APP_ABOUT;
                render(false);
            }
        });
        page.addView(ac, matchWrap());
        page.addView(Ui.space(this, 8));
        addFooter();
    }

    private View orderBtn(int icon, boolean enabled, final Runnable run) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(new RippleDrawable(ColorStateList.valueOf(Ui.alpha(Ui.INK, 0.12f)),
                Ui.round(this, Ui.TINT, 11), Ui.round(this, 0xFFFFFFFF, 11)));
        IconView ic = new IconView(this, icon);
        ic.setColor(enabled ? Ui.INK : Ui.INK3);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(15), dp(15));
        ip.gravity = Gravity.CENTER;
        f.addView(ic, ip);
        f.setAlpha(enabled ? 1f : 0.38f);
        f.setClickable(enabled);
        f.setFocusable(enabled);
        if (enabled) {
            f.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    run.run();
                }
            });
        }
        return f;
    }

    // ------------------------------------------------------------------ 使用指南
    private void buildGuide() {
        addSubHeader("使用指南", "GUIDE", "每个工具都围绕同一套流程：选文件 → 看自动识别出的可转换格式 → 选目标格式与选项 → 转换 → 保存到手机。", Ui.TEAL);

        String[][] sec = {
                {"01", "通用转换", "首页最上方的蓝色大卡片。点它选一个任意文件，应用会自动识别文件类型，并列出它能转换成的全部格式；点选目标格式，再按「开始转换」。"},
                {"02", "视频转音频", "从视频里抽出音轨，可输出 MP3、M4A、WAV。MP3 / M4A 可选码率，WAV 为无损；原视频不会被改动。"},
                {"03", "音频转视频", "给音频配上一块纯黑画面并输出 MP4。可选竖屏 9:16、横屏 16:9、方形 1:1，画面保持纯黑，体积很小。"},
                {"04", "音频格式转换", "MP3、M4A、WAV 之间互相转换，同样支持码率选择。"},
                {"05", "视频转 GIF", "截取视频前 5 / 10 / 15 秒，宽度可选 240 / 320 / 400 px，生成循环播放的动图。"},
                {"06", "压缩包转换", "ZIP、TAR、TAR.GZ 之间互转；也可以点「解压到文件夹」，把压缩包内容全部展开后逐个或一次保存。"},
                {"07", "文本转长图", "把 TXT、Markdown、HTML、RTF、XML 等文本排成一张或几张长图，支持 PNG / JPG / WEBP，可调字号与风格；内容很长时会自动分页。"},
                {"08", "文本转 PDF", "把纯文本排成多页 A4 文档，可调字号与页边距，适合打印或归档。"},
                {"09", "图片格式转换", "PNG、JPG、WEBP、BMP、ICO、GIF 之间互转，可设最长边与画质，能在压缩体积的同时保持清晰。"},
                {"10", "图片转 PDF / PDF 转图片", "图片转 PDF 可自适应原图比例，也能把多张图排进一页 A4；PDF 转图片会把每一页渲染成 PNG / JPG / WEBP。"},
                {"11", "表格数据转换", "CSV、TSV、JSON 可在 JSON、CSV、TSV、XML、YAML、HTML 之间互转，表格里的行列会被完整保留。"},
                {"12", "批量进行", "第二个页面。一次多选多个文件（重复的会自动跳过），为每个文件单独点选目标格式，然后点「开始批量转换」；完成后可以单独保存，也可以点「保存全部结果」把全部文件写进你选定的文件夹。"},
                {"13", "应用中心", "第三个页面：关于我们、赞助我们（内含赞赏码与分享）、设置（打开 / 关闭深色模式，调整工具排序）、使用指南、开源协议与清理缓存。"},
                {"14", "保存与隐私", "保存时会打开系统文件选择器：单个文件选位置与文件名，多个文件选一个文件夹。全部转换都在本机完成，应用没有联网权限。"},
                {"15", "开源协议", "格式大师是公开源码的开源项目：欢迎学习、自用与改进；但禁止商用，禁止任何形式用它牟利。可保存赞赏码到手机，方便在微信里扫一扫支持作者。"},
        };
        int[] acc = {Ui.ACCENT, Ui.ACCENT, Ui.ACCENT, Ui.TEAL, Ui.AMBER, Ui.AMBER, Ui.VIOLET, Ui.VIOLET,
                Ui.GREEN, Ui.AMBER, Ui.TEAL, Ui.ACCENT, Ui.VIOLET, Ui.GREEN, Ui.VIOLET};
        for (int i = 0; i < sec.length; i++) {
            page.addView(guideCard(sec[i][0], sec[i][1], sec[i][2], acc[i]), mm(MATCH, WRAP, 0, 0, 0, 12));
        }
        page.addView(privacyRow(), mm(MATCH, WRAP, 0, 6, 0, 0));
        addFooter();
    }

    private LinearLayout guideCard(String num, String title, String body, int accent) {
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.TOP);
        TextView n = Ui.serif(this, num, 20f, accent, true);
        r.addView(n, new LinearLayout.LayoutParams(dp(36), WRAP));
        LinearLayout c = Ui.column(this);
        c.addView(Ui.serif(this, title, 15.5f, Ui.INK, true));
        TextView b = Ui.text(this, body, 12.5f, Ui.INK2, 0);
        b.setLineSpacing(dp(4), 1f);
        c.addView(b, mm(MATCH, WRAP, 0, 7, 0, 0));
        r.addView(c, new LinearLayout.LayoutParams(0, WRAP, 1f));
        card.addView(r);
        return card;
    }

    // ------------------------------------------------------------------ 清理缓存
    private void buildCache() {
        addSubHeader("清理缓存", "CLEAN", null, Ui.GREEN);
        final long bytes = cacheBytes();
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(16), dp(22), dp(16), dp(22));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(Ui.iconTile(this, Ui.GREEN, Ui.GREEN_SOFT, 58, 18, IconView.TRASH, 28));
        card.addView(Ui.serif(this, FileGateway.prettySize(bytes), 28f, Ui.INK, true),
                mm(WRAP, WRAP, 0, 14, 0, 0));
        card.addView(Ui.text(this, "当前缓存占用", 11.5f, Ui.INK3, 0), mm(WRAP, WRAP, 0, 5, 0, 0));
        TextView desc = Ui.text(this, "缓存里是转换、解压、预览时产生的临时文件与工作副本。清理不会删除你已经保存到手机里的作品。", 12.5f, Ui.INK2, 0);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(4), 1f);
        card.addView(desc, mm(MATCH, WRAP, 0, 16, 0, 0));
        GlassButton clean = new GlassButton(this, bytes <= 0 ? "缓存已经干干净净" : "立即清理",
                GlassButton.PRIMARY, Ui.ACCENT);
        clean.setEnabled(bytes > 0);
        clean.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long freed = clearCaches();
                cacheNote = freed > 0 ? "已清理 " + FileGateway.prettySize(freed) : "没有可清理的内容";
                render(true);
                toast(cacheNote);
            }
        });
        card.addView(clean, mm(MATCH, 50, 0, 18, 0, 0));
        if (cacheNote.length() > 0) {
            LinearLayout cr = Ui.row(this);
            cr.setGravity(Gravity.CENTER);
            IconView ck = new IconView(this, IconView.CHECK);
            ck.setColor(Ui.GREEN);
            cr.addView(ck, new LinearLayout.LayoutParams(dp(15), dp(15)));
            cr.addView(Ui.text(this, cacheNote, 12f, Ui.GREEN, 1), mm(WRAP, WRAP, 6, 0, 0, 0));
            card.addView(cr, mm(WRAP, WRAP, 0, 12, 0, 0));
        }
        page.addView(card, matchWrap());

        page.addView(Ui.space(this, 24));
        page.addView(Ui.sectionHead(this, "缓存包含", "CONTAINS", Ui.TEAL));
        page.addView(Ui.space(this, 11));
        LinearLayout list = Ui.card(this);
        list.setPadding(dp(15), dp(4), dp(15), dp(4));
        list.addView(itemRow(IconView.AUDIO, Ui.ACCENT, Ui.ACCENT_SOFT, "转换临时文件", "输出目录里的中间产物与已转换的结果副本"));
        list.addView(Ui.hairline(this));
        list.addView(itemRow(IconView.ARCHIVE, Ui.AMBER, Ui.AMBER_SOFT, "解压工作目录", "解压压缩包时展开出来的文件"));
        list.addView(Ui.hairline(this));
        list.addView(itemRow(IconView.IMAGE, Ui.GREEN, Ui.GREEN_SOFT, "其它缓存", "图片缩略、字体渲染等临时数据"));
        page.addView(list, matchWrap());

        page.addView(Ui.space(this, 16));
        page.addView(para("提示：转换完成后请及时用「保存」写入手机；清理缓存后，尚未保存的转换结果会被移除。", 11.5f, Ui.INK3), mm(MATCH, WRAP, 2, 0, 2, 0));
        page.addView(Ui.space(this, 8));
        addFooter();
    }

    private long dirSize(File f) {
        if (f == null || !f.exists()) return 0L;
        if (f.isFile()) return f.length();
        long s = 0L;
        File[] cs = f.listFiles();
        if (cs != null) {
            for (File c : cs) s += dirSize(c);
        }
        return s;
    }

    private long cacheBytes() {
        long s = dirSize(getCacheDir());
        try {
            File ext = getExternalCacheDir();
            if (ext != null) s += dirSize(ext);
        } catch (Exception ignored) { }
        return s;
    }

    private long clearCaches() {
        long before = cacheBytes();
        deleteChildren(getCacheDir());
        try {
            deleteChildren(getExternalCacheDir());
        } catch (Exception ignored) { }
        return Math.max(0L, before - cacheBytes());
    }

    private void deleteChildren(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] cs = dir.listFiles();
        if (cs == null) return;
        for (File c : cs) deleteRecursive(c);
    }

    private void deleteRecursive(File f) {
        if (f == null) return;
        if (f.isDirectory()) {
            File[] cs = f.listFiles();
            if (cs != null) {
                for (File c : cs) deleteRecursive(c);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
