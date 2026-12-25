package com.kongzan.formatmaster.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** 「通用转换」主卡的背景：钴蓝到青色的斜向渐变 + 光晕 + 同心环，圆角裁切。 */
public class HeroBackdrop extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();

    public HeroBackdrop(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(c, 1f));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float rad = Ui.dp(getContext(), 24);
        clip.reset();
        rect.set(0, 0, w, h);
        clip.addRoundRect(rect, rad, rad, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);

        boolean dk = Ui.dark;
        int c0 = dk ? 0xFF152F6E : 0xFF14378F;
        int c1 = dk ? 0xFF2C54B8 : 0xFF2555C8;
        int c2 = dk ? 0xFF1C6E8C : 0xFF2A93C4;
        fill.setShader(new LinearGradient(0f, 0f, w, h, new int[]{c0, c1, c2},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, fill);

        // 右上白色柔光
        fill.setShader(new RadialGradient(w * 0.86f, -h * 0.15f, w * 0.62f,
                new int[]{Ui.alpha(0xFFFFFFFF, dk ? 0.22f : 0.34f), 0},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, fill);

        // 左下青色透光
        fill.setShader(new RadialGradient(w * 0.02f, h * 1.08f, w * 0.55f,
                new int[]{Ui.alpha(0xFF3FD2E0, 0.42f), 0},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, fill);

        // 右侧同心环
        float cx = w * 0.93f, cy = h * 0.42f;
        line.setShader(null);
        for (int i = 1; i <= 3; i++) {
            line.setColor(Ui.alpha(0xFFFFFFFF, 0.11f - i * 0.02f));
            line.setStrokeWidth(Ui.dp(getContext(), 1f));
            canvas.drawCircle(cx, cy, w * 0.14f + i * w * 0.115f, line);
        }

        // 斜向一道高光
        Path sheen = new Path();
        sheen.moveTo(w * 0.52f, 0f);
        sheen.lineTo(w * 0.78f, 0f);
        sheen.lineTo(w * 0.52f, h);
        sheen.lineTo(w * 0.26f, h);
        sheen.close();
        fill.setShader(new LinearGradient(w * 0.3f, 0f, w * 0.75f, h,
                new int[]{0, Ui.alpha(0xFFFFFFFF, 0.10f), 0},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(sheen, fill);
        canvas.restore();

        // 顶部玻璃边
        fill.setShader(new LinearGradient(0f, 0f, 0f, h,
                new int[]{Ui.alpha(0xFFFFFFFF, 0.42f), Ui.alpha(0xFFFFFFFF, 0.06f), Ui.alpha(0xFFFFFFFF, 0.18f)},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Ui.dp(getContext(), 1.3f));
        line.setShader(new LinearGradient(0f, 0f, 0f, h,
                new int[]{Ui.alpha(0xFFFFFFFF, 0.55f), Ui.alpha(0xFFFFFFFF, 0.10f), Ui.alpha(0xFFFFFFFF, 0.26f)},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        rect.set(Ui.dp(getContext(), 0.8f), Ui.dp(getContext(), 0.8f),
                w - Ui.dp(getContext(), 0.8f), h - Ui.dp(getContext(), 0.8f));
        canvas.drawRoundRect(rect, rad, rad, line);
    }
}
