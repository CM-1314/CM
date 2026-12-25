package com.kongzan.formatmaster.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * 液态玻璃按钮。
 * 结构自下而上：彩色柔影 → 玻璃体渐变 → 跟随手指的光斑 → 顶部镜面 → 底部内反射 / 焦散 →
 * 斜向扫光 → 松手扩散的液面涟漪 → 高光玻璃边 → 文字浮雕。
 * 交互：按下 0.97 挤压回弹（带惯性）、光斑被手指拖动、松手涟漪 + 扫光、待机时偶尔滑过一道高光、忙碌时来回流动。
 */
public class GlassButton extends View {

    public static final int PRIMARY = 0;
    public static final int SUBTLE = 1;

    private final String label;
    private final int style;
    private final int accent;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path();
    private final RectF rect = new RectF();

    // 动画状态
    private float press;          // 0..1 按下程度（可带过冲）
    private float blobX = -1f;    // 光斑位置
    private float blobY = -1f;
    private float sweep;          // 0..1 扫光位置，<0 表示不显示
    private float ripple;         // 0..1 涟漪扩散
    private float rippleX;
    private float rippleY;

    private boolean touching;
    private boolean busy;
    private boolean attached;

    private ValueAnimator pressAnim;
    private ValueAnimator blobAnim;
    private ValueAnimator sweepAnim;
    private ValueAnimator rippleAnim;
    private ValueAnimator busyAnim;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable idleSheen = new Runnable() {
        @Override
        public void run() {
            if (!attached) return;
            if (!touching && isEnabled() && !busy && isShown()) startSweep(1500, 0f);
            handler.postDelayed(this, 5200);
        }
    };

    public GlassButton(Context context, String label, int style) {
        this(context, label, style, Ui.ACCENT);
    }

    public GlassButton(Context context, String label, int style, int accent) {
        super(context);
        this.label = label;
        this.style = style;
        this.accent = accent;
        setClickable(true);
        setFocusable(true);
        setContentDescription(label);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(Ui.sp(context, style == PRIMARY ? 16.5f : 14f));
        textPaint.setLetterSpacing(0.035f);
        textShadow.setTextAlign(Paint.Align.CENTER);
        textShadow.setTypeface(textPaint.getTypeface());
        textShadow.setTextSize(textPaint.getTextSize());
        textShadow.setLetterSpacing(0.035f);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
    }

    public void setBusy(boolean busy) {
        if (this.busy == busy) return;
        this.busy = busy;
        if (busy) {
            startBusy();
        } else if (busyAnim != null) {
            busyAnim.cancel();
            busyAnim = null;
            sweep = -1f;
        }
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        blobX = -1f;
        sweep = -1f;
        handler.postDelayed(idleSheen, 900);
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        handler.removeCallbacksAndMessages(null);
        if (busyAnim != null) { busyAnim.cancel(); busyAnim = null; }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = Ui.dpI(getContext(), style == PRIMARY ? 58 : 46);
        setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(height, heightSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (blobX < 0) {
            blobX = restX(w);
            blobY = restY(h);
        }
    }

    private float restX(float w) { return w * 0.30f; }
    private float restY(float h) { return h * 0.24f; }

    @Override
    protected void onDraw(Canvas canvas) {
        Context c = getContext();
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        boolean primary = style == PRIMARY;
        float inset = Ui.dp(c, 1.2f);
        float radius = h / 2f;
        float cx = w / 2f;
        float cy = h / 2f;
        float p = Math.max(0f, Math.min(1.15f, press));
        float depth = Ui.dp(c, 1.6f) * p;
        int tint = Ui.blend(accent, 0xFFFFFFFF, 0.87f);
        int shadowColor = Ui.blend(accent, 0xFF0B0D12, 0.72f);
        boolean off = !isEnabled() || busy;
        boolean dk = Ui.dark;

        // 0. 底部椭圆柔影（随按压缩短）
        float shY = h * 0.90f;
        canvas.save();
        canvas.scale(1f, 0.36f - 0.05f * p, cx, shY);
        fill.setShader(new RadialGradient(cx, shY, w * 0.54f,
                new int[]{Ui.alpha(shadowColor, 0.42f + 0.08f * p), Ui.alpha(shadowColor, 0.16f), 0},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, shY, w * 0.54f, fill);
        canvas.restore();
        fill.setShader(null);

        // 挤压：横向微胀、纵向压缩，再整体下沉一点
        canvas.save();
        canvas.translate(0f, depth);
        canvas.scale(1f + 0.014f * p, 1f - 0.042f * p, cx, cy);

        rect.set(inset, inset, w - inset, h - inset);
        float bodyRadius = radius - inset;
        body.reset();
        body.addRoundRect(rect, bodyRadius, bodyRadius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(body);

        // 1. 玻璃体：竖向渐变
        if (primary) {
            fill.setShader(new LinearGradient(0f, inset, 0f, h - inset,
                    new int[]{Ui.blend(accent, 0xFFFFFFFF, 0.46f), accent, Ui.blend(accent, 0xFF000000, 0.24f)},
                    new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
        } else {
            fill.setShader(new LinearGradient(0f, inset, 0f, h - inset,
                    dk ? new int[]{0xFF2C313A, Ui.blend(tint, 0xFF22262D, 0.74f), Ui.blend(tint, 0xFF15181D, 0.82f)}
                            : new int[]{0xFFFDFEFF, Ui.blend(tint, 0xFFFFFFFF, 0.55f), Ui.blend(tint, 0xFFDDE3EC, 0.55f)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawPath(body, fill);

        // 2. 底部偏右的色光透入
        fill.setShader(new RadialGradient(w * 0.82f, h * 0.95f, w * 0.62f,
                new int[]{Ui.alpha(primary ? 0xFFFFFFFF : accent, primary ? 0.10f : (dk ? 0.20f : 0.13f)), 0},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(body, fill);

        // 3. 跟随手指的液态光斑
        if (blobX < 0) { blobX = restX(w); blobY = restY(h); }
        float blobR = Math.max(w, h) * 0.92f;
        if (primary) {
            fill.setShader(new RadialGradient(blobX, blobY, blobR,
                    new int[]{Ui.alpha(0xFFFFFFFF, 0.34f + 0.30f * p), Ui.alpha(0xFFFFFFFF, 0.10f + 0.10f * p), 0},
                    new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        } else {
            fill.setShader(new RadialGradient(blobX, blobY, blobR,
                    dk ? new int[]{Ui.alpha(0xFFFFFFFF, 0.20f + 0.18f * p), Ui.alpha(tint, 0.20f + 0.20f * p), 0}
                            : new int[]{Ui.alpha(0xFFFFFFFF, 0.72f + 0.2f * p), Ui.alpha(tint, 0.50f + 0.25f * p), 0},
                    new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawPath(body, fill);

        // 4. 顶部镜面 + 一抹弧形高光
        fill.setShader(new LinearGradient(0f, inset, 0f, inset + h * 0.52f,
                new int[]{Ui.alpha(0xFFFFFFFF, primary ? 0.42f : (dk ? 0.18f : 0.80f)), Ui.alpha(0xFFFFFFFF, dk ? 0.04f : 0.10f), 0},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(body, fill);
        rect.set(inset + w * 0.045f, inset + Ui.dp(c, 2.2f), w - inset - w * 0.045f, inset + h * 0.36f);
        fill.setShader(new LinearGradient(0f, rect.top, 0f, rect.bottom,
                new int[]{Ui.alpha(0xFFFFFFFF, dk ? 0.18f : 0.46f), Ui.alpha(0xFFFFFFFF, 0.04f), 0},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, fill);

        // 5. 底部厚度：内阴影 + 按下去时亮起的焦散内缘
        fill.setShader(new LinearGradient(0f, h * 0.50f, 0f, h - inset,
                new int[]{0, Ui.alpha(shadowColor, 0.05f + 0.12f * p), Ui.alpha(shadowColor, 0.10f + 0.20f * p)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(body, fill);
        rim.setStrokeWidth(Ui.dp(c, 1.6f));
        rim.setShader(new LinearGradient(0f, h * 0.58f, 0f, h - inset,
                new int[]{0, Ui.alpha(0xFFFFFFFF, 0.10f + 0.16f * p), Ui.alpha(0xFFFFFFFF, 0.34f + 0.40f * p)},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        rect.set(inset + Ui.dp(c, 2.4f), inset + Ui.dp(c, 2.0f), w - inset - Ui.dp(c, 2.4f), h - inset - Ui.dp(c, 1.8f));
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, rim);
        rim.setShader(null);

        // 6. 斜向扫光（按下 / 待机 / 忙碌流动）
        if (sweep >= 0f && sweep <= 1f) {
            float span = w * 0.30f + h * 0.48f;
            float x = -span * 0.4f + (w + span * 0.8f) * sweep;
            fill.setShader(new LinearGradient(x, h, x + span, 0f,
                    new int[]{0, Ui.alpha(0xFFFFFFFF, 0.44f), 0},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, w, h, fill);
        }

        // 7. 松手后的液面涟漪
        if (ripple > 0f && ripple < 1f) {
            float maxD = Math.max(
                    (float) Math.hypot(Math.max(rippleX, w - rippleX), Math.max(rippleY, h - rippleY)), 1f);
            float r = maxD * (0.12f + 0.88f * ripple);
            float a = 1f - ripple;
            fill.setShader(new RadialGradient(rippleX, rippleY, Math.max(r, 1f),
                    new int[]{0, 0, Ui.alpha(0xFFFFFFFF, 0.34f * a), Ui.alpha(tint, 0.30f * a), 0},
                    new float[]{0f, 0.70f, 0.86f, 0.93f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(rippleX, rippleY, r, fill);
        }

        // 8. 禁用 / 忙碌：整体蒙一层奶白
        if (off) {
            fill.setShader(null);
            fill.setColor(dk ? Ui.alpha(Ui.NAV, 0.62f) : 0xB8F3F4F6);
            canvas.drawPath(body, fill);
        }
        fill.setShader(null);
        canvas.restore();

        // 9. 玻璃边：上沿亮、中腰透、下沿反光
        rim.setStrokeWidth(Ui.dp(c, 1.15f));
        rim.setShader(new LinearGradient(0f, inset, 0f, h - inset,
                primary
                        ? new int[]{Ui.alpha(0xFFFFFFFF, 0.85f), Ui.alpha(0xFFFFFFFF, 0.18f), Ui.alpha(0xFFFFFFFF, 0.52f)}
                        : dk ? new int[]{Ui.alpha(0xFFFFFFFF, 0.36f), Ui.alpha(accent, 0.48f), Ui.alpha(accent, 0.70f)}
                        : new int[]{Ui.alpha(0xFFFFFFFF, 1f), Ui.alpha(accent, 0.22f), Ui.alpha(accent, 0.42f)},
                new float[]{0f, 0.46f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, bodyRadius - Ui.dp(c, 1f), bodyRadius - Ui.dp(c, 1f), rim);
        rim.setShader(null);

        // 10. 文字
        String s = label == null ? "" : label;
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f + Ui.dp(c, 0.3f);
        int textColor = primary ? 0xFFFFFFFF : Ui.INK;
        float ta = off ? 0.42f : 1f;
        if (primary) {
            textShadow.setColor(Ui.alpha(accent, 0.55f * ta));
            textShadow.setShadowLayer(Ui.dp(c, 2.2f), 0f, Ui.dp(c, 1f), Ui.alpha(0xFF000000, 0.35f * ta));
            canvas.drawText(s, cx, baseline, textShadow);
            textPaint.setColor(Ui.alpha(textColor, 0.98f * ta));
            canvas.drawText(s, cx, baseline, textPaint);
        } else {
            textPaint.setColor(Ui.alpha(textColor, 0.92f * ta));
            canvas.drawText(s, cx, baseline + Ui.dp(c, 0.6f), textPaint);
            textPaint.setColor(Ui.alpha(textColor, ta));
            canvas.drawText(s, cx, baseline, textPaint);
        }
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                animatePress(1f, 170, null);
                moveBlob(x, y, 180);
                startRipple(x, y, 0f);
                startSweep(520, 0f);
                return true;
            case MotionEvent.ACTION_MOVE: {
                boolean inside = x > -getWidth() * 0.2f && x < getWidth() * 1.2f
                        && y > -getHeight() * 0.6f && y < getHeight() * 1.6f;
                if (touching != inside) {
                    touching = inside;
                    animatePress(inside ? 1f : 0f, inside ? 130 : 260, null);
                }
                if (inside) moveBlob(x, y, 110);
                return true;
            }
            case MotionEvent.ACTION_UP: {
                boolean inside = x >= 0 && x <= getWidth() && y >= 0 && y <= getHeight();
                touching = false;
                animatePress(0f, 360, null);
                returnBlob(300);
                if (inside) {
                    startRipple(x, y, 1f);
                    startSweep(620, 0f);
                    performClick();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                animatePress(0f, 300, null);
                returnBlob(320);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void animatePress(final float target, long duration, final Runnable end) {
        if (pressAnim != null) pressAnim.cancel();
        pressAnim = ValueAnimator.ofFloat(press, target);
        pressAnim.setDuration(duration);
        pressAnim.setInterpolator(target > press
                ? new DecelerateInterpolator(1.6f)
                : new android.view.animation.OvershootInterpolator(2.4f));
        pressAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                press = (float) a.getAnimatedValue();
                if (press < 0f) press = 0f;
                invalidate();
            }
        });
        if (end != null) {
            pressAnim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator a) { end.run(); }
            });
        }
        pressAnim.start();
    }

    private void moveBlob(float x, float y, long duration) {
        if (getWidth() == 0) return;
        if (blobAnim != null) blobAnim.cancel();
        blobAnim = ValueAnimator.ofFloat(blobX, x);
        final float fromY = blobY;
        blobAnim.setDuration(duration);
        blobAnim.setInterpolator(new DecelerateInterpolator());
        blobAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float t = a.getAnimatedFraction();
                blobX = (float) a.getAnimatedValue();
                blobY = fromY + (touchY - fromY) * t;
                invalidate();
            }
        });
        touchY = y;
        blobAnim.start();
    }

    private float touchY;

    private void returnBlob(long duration) {
        if (blobAnim != null) blobAnim.cancel();
        final float fx = blobX, fy = blobY;
        final float tx = restX(getWidth()), ty = restY(getHeight());
        blobAnim = ValueAnimator.ofFloat(0f, 1f);
        blobAnim.setDuration(duration);
        blobAnim.setInterpolator(new DecelerateInterpolator(1.3f));
        blobAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float t = (float) a.getAnimatedValue();
                blobX = fx + (tx - fx) * t;
                blobY = fy + (ty - fy) * t;
                invalidate();
            }
        });
        blobAnim.start();
    }

    private void startSweep(long duration, float from) {
        if (busy && duration < 1400) { /* 忙碌动画自己会接管 */ }
        if (sweepAnim != null) sweepAnim.cancel();
        sweepAnim = ValueAnimator.ofFloat(from, 1f);
        sweepAnim.setDuration(duration);
        sweepAnim.setInterpolator(new DecelerateInterpolator(1.2f));
        sweepAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                sweep = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        sweepAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (!busy) sweep = -1f;
                invalidate();
            }
        });
        sweepAnim.start();
    }

    private void startRipple(float x, float y, float from) {
        rippleX = x;
        rippleY = y;
        if (rippleAnim != null) rippleAnim.cancel();
        rippleAnim = ValueAnimator.ofFloat(from, 1f);
        rippleAnim.setDuration((long) (620 * (1f - from * 0.5f)));
        rippleAnim.setInterpolator(new DecelerateInterpolator(1.1f));
        rippleAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                ripple = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        rippleAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                ripple = 0f;
                invalidate();
            }
        });
        rippleAnim.start();
    }

    private void startBusy() {
        if (busyAnim != null) busyAnim.cancel();
        if (sweepAnim != null) { sweepAnim.cancel(); sweepAnim = null; }
        busyAnim = ValueAnimator.ofFloat(-0.35f, 1.35f);
        busyAnim.setDuration(1250);
        busyAnim.setRepeatCount(ValueAnimator.INFINITE);
        busyAnim.setRepeatMode(ValueAnimator.RESTART);
        busyAnim.setInterpolator(new LinearInterpolator());
        busyAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                sweep = Math.max(0f, Math.min(1f, (float) a.getAnimatedValue()));
                invalidate();
            }
        });
        busyAnim.start();
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
