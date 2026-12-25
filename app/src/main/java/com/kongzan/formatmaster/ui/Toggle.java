package com.kongzan.formatmaster.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** 胶囊开关，Thumb 带软阴影与滑动回弹。 */
public class Toggle extends View {

    public interface Listener {
        void onToggle(boolean checked);
    }

    private boolean checked;
    private float pos; // 0..1
    private ValueAnimator anim;
    private Listener listener;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();

    public Toggle(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        setContentDescription("开关");
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value) {
        setChecked(value, false);
    }

    public void setChecked(boolean value, boolean animate) {
        checked = value;
        float target = value ? 1f : 0f;
        if (!animate) {
            if (anim != null) anim.cancel();
            pos = target;
            invalidate();
            return;
        }
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(pos, target);
        anim.setDuration(220);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                pos = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Ui.dpI(getContext(), 54), Ui.dpI(getContext(), 32));
    }

    @Override
    public boolean performClick() {
        checked = !checked;
        setChecked(checked, true);
        if (listener != null) listener.onToggle(checked);
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context c = getContext();
        float w = getWidth(), h = getHeight();
        float r = h / 2f;
        track.set(0f, 0f, w, h);

        int off = Ui.dark ? Ui.blend(Ui.CARD, Ui.INK, 0.10f) : Ui.blend(Ui.TINT, Ui.INK, 0.04f);
        int on = Ui.ACCENT;
        fill.setShader(null);
        fill.setColor(Ui.blend(off, on, pos));
        canvas.drawRoundRect(track, r, r, fill);
        // 开启时内侧顶部暗一档，增加体积感
        if (pos > 0.02f) {
            fill.setColor(Ui.alpha(Ui.blend(Ui.ACCENT_DEEP, 0xFF000000, 0.3f), 0.35f * pos));
            RectF in = new RectF(Ui.dp(c, 1.5f), Ui.dp(c, 1.5f), w - Ui.dp(c, 1.5f), h * 0.5f);
            canvas.drawRoundRect(in, r, r, fill);
        }
        float tr = r - Ui.dp(c, 3.2f);
        float cx = r + (w - 2 * r) * pos;
        float cy = h / 2f;
        shade.setShader(new RadialGradient(cx, cy + Ui.dp(c, 1.6f), tr * 1.35f,
                new int[]{Ui.alpha(0xFF000000, 0.26f), Ui.alpha(0xFF000000, 0.10f), 0},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy + Ui.dp(c, 1.2f), tr * 1.25f, shade);
        shade.setShader(null);
        thumb.setShader(new RadialGradient(cx - tr * 0.3f, cy - tr * 0.4f, tr * 1.6f,
                new int[]{0xFFFFFFFF, 0xFFF3F3F1, 0xFFDDDCD8},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, tr, thumb);
        thumb.setShader(null);
        // 关闭时 Thumb 中心小圆点提示
        fill.setColor(Ui.alpha(Ui.INK3, 0.55f * (1f - pos)));
        canvas.drawCircle(cx, cy, Ui.dp(c, 2.2f), fill);
    }
}
