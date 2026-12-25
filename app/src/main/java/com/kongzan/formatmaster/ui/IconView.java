package com.kongzan.formatmaster.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** 手绘线条图标，24×24 网格等比缩放；颜色可跟随即时主题点缀色。 */
public class IconView extends View {

    public static final int VIDEO_TO_AUDIO = 0;
    public static final int AUDIO_TO_VIDEO = 1;
    public static final int ARCHIVE = 2;
    public static final int TEXT_TO_IMAGE = 3;
    public static final int IMAGE = 4;
    public static final int RETURN = 5;
    public static final int AUDIO = 6;
    public static final int GIF = 7;
    public static final int DOC_PDF = 8;
    public static final int IMAGE_PDF = 9;
    public static final int PDF_IMAGE = 10;
    public static final int DATA = 11;
    public static final int UNIVERSAL = 12;
    public static final int BATCH = 13;
    public static final int APPS = 14;
    public static final int INFO = 15;
    public static final int HEART = 16;
    public static final int SETTINGS = 17;
    public static final int GUIDE = 18;
    public static final int TRASH = 19;
    public static final int SUN = 20;
    public static final int MOON = 21;
    public static final int CHEVRON = 22;
    public static final int PLUS = 23;
    public static final int CLOSE = 24;
    public static final int CHECK = 25;
    public static final int UP = 26;
    public static final int DOWN = 27;
    public static final int SHARE = 28;
    public static final int UPLOAD = 29;
    public static final int EXTRACT = 30;
    public static final int FOLDER = 31;
    public static final int LOCK = 32;
    public static final int LICENSE = 33;

    private final int type;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private int color = 0xFF2A2D33;
    private int knockout = 0xFFFFFFFF;

    public IconView(Context c, int type) {
        super(c);
        this.type = type;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    public void setColor(int color) {
        this.color = color;
        paint.setColor(color);
        invalidate();
    }

    /** 图标内部镂空处用的底色（一般给图标底板的颜色）。 */
    public void setKnockout(int color) {
        this.knockout = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        canvas.save();
        canvas.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        canvas.scale(s, s);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);
        paint.setColor(color);
        switch (type) {
            case VIDEO_TO_AUDIO:
                strokeRect(canvas, 2.2f, 4.6f, 13.8f, 17.4f, 2.2f);
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(6.6f, 8.2f);
                path.lineTo(10.8f, 11f);
                path.lineTo(6.6f, 13.8f);
                path.close();
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.STROKE);
                drawBars(canvas, 16.4f, 11.2f);
                break;
            case AUDIO_TO_VIDEO:
                strokeRect(canvas, 2.4f, 5.2f, 21.6f, 18.8f, 2.4f);
                canvas.drawLine(2.4f, 9.2f, 21.6f, 9.2f, paint);
                canvas.drawLine(2.4f, 14.8f, 21.6f, 14.8f, paint);
                paint.setStyle(Paint.Style.FILL);
                rect.set(5.6f, 10.6f, 6.8f, 13.4f);
                canvas.drawRoundRect(rect, 0.5f, 0.5f, paint);
                rect.set(8.6f, 10.6f, 9.8f, 13.4f);
                canvas.drawRoundRect(rect, 0.5f, 0.5f, paint);
                rect.set(14.2f, 10.6f, 15.4f, 13.4f);
                canvas.drawRoundRect(rect, 0.5f, 0.5f, paint);
                rect.set(17.2f, 10.6f, 18.4f, 13.4f);
                canvas.drawRoundRect(rect, 0.5f, 0.5f, paint);
                canvas.drawCircle(12f, 12f, 1.6f, paint);
                break;
            case ARCHIVE:
                strokeRect(canvas, 2.6f, 6.4f, 18.8f, 17.6f, 2.2f);
                canvas.drawLine(2.6f, 10.4f, 18.8f, 10.4f, paint);
                canvas.drawLine(10.7f, 10.4f, 10.7f, 13.4f, paint);
                paint.setStyle(Paint.Style.FILL);
                rect.set(9.5f, 13.6f, 11.9f, 16f);
                canvas.drawRoundRect(rect, 0.6f, 0.6f, paint);
                strokeBars(canvas, 17.6f, 11.2f);
                break;
            case TEXT_TO_IMAGE:
                strokeRect(canvas, 2.2f, 3.4f, 13.2f, 18.2f, 1.8f);
                canvas.drawLine(4.8f, 7.4f, 10.8f, 7.4f, paint);
                canvas.drawLine(4.8f, 10.4f, 10.8f, 10.4f, paint);
                canvas.drawLine(4.8f, 13.4f, 8.8f, 13.4f, paint);
                paint.setStyle(Paint.Style.FILL);
                rect.set(9.6f, 12.2f, 21.6f, 21.4f);
                canvas.drawRoundRect(rect, 1.8f, 1.8f, paint);
                paint.setColor(knockout);
                paint.setStrokeWidth(1.4f);
                paint.setStyle(Paint.Style.STROKE);
                path.reset();
                path.moveTo(11.2f, 19.4f);
                path.lineTo(14.4f, 15.8f);
                path.lineTo(16.8f, 18.2f);
                path.lineTo(18.6f, 16.4f);
                path.lineTo(20.8f, 19.4f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(18.4f, 14.6f, 0.85f, paint);
                break;
            case IMAGE:
                strokeRect(canvas, 2.4f, 4f, 17f, 16.6f, 2f);
                path.reset();
                path.moveTo(4.6f, 14.6f);
                path.lineTo(7.8f, 11.2f);
                path.lineTo(10.6f, 13.8f);
                path.lineTo(12.4f, 12f);
                path.lineTo(15f, 14.6f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(13.2f, 8.2f, 1.3f, paint);
                paint.setStyle(Paint.Style.STROKE);
                path.reset();
                path.moveTo(17.8f, 17.4f);
                path.lineTo(21.2f, 17.4f);
                path.lineTo(18.8f, 20.8f);
                canvas.drawPath(path, paint);
                break;
            case RETURN:
                path.reset();
                path.moveTo(14.4f, 4.6f);
                path.lineTo(7.2f, 11.6f);
                path.lineTo(14.4f, 18.6f);
                canvas.drawPath(path, paint);
                break;
            case AUDIO:
                canvas.drawLine(3.2f, 12f, 3.2f, 12f, paint);
                float[] xs = {6.4f, 9.2f, 12f, 14.8f, 17.6f, 20.4f};
                float[] hs = {5f, 11f, 17f, 12.5f, 8f, 3.5f};
                paint.setStrokeWidth(1.9f);
                for (int i = 0; i < xs.length; i++) {
                    canvas.drawLine(xs[i], 12f - hs[i] / 2f, xs[i], 12f + hs[i] / 2f, paint);
                }
                break;
            case GIF:
                strokeRect(canvas, 2.2f, 5f, 21.8f, 19f, 3f);
                paint.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(9.4f, 8.6f);
                path.lineTo(15.4f, 12f);
                path.lineTo(9.4f, 15.4f);
                path.close();
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.STROKE);
                strokeBars(canvas, 19.8f, 7.6f);
                break;
            case DOC_PDF:
                docOutline(canvas, 4.2f, 2.6f, 19.8f, 21.4f, 10.6f);
                canvas.drawLine(7.6f, 9.8f, 14.2f, 9.8f, paint);
                canvas.drawLine(7.6f, 12.2f, 16.2f, 12.2f, paint);
                canvas.drawLine(7.6f, 14.6f, 16.2f, 14.6f, paint);
                canvas.drawLine(7.6f, 17f, 12.4f, 17f, paint);
                break;
            case IMAGE_PDF:
                strokeRect(canvas, 2.4f, 3.4f, 14.2f, 11.4f, 1.6f);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(10.8f, 6.2f, 1.1f, paint);
                paint.setStyle(Paint.Style.STROKE);
                path.reset();
                path.moveTo(4.4f, 10f);
                path.lineTo(7.4f, 7.2f);
                path.lineTo(9.6f, 9.2f);
                path.lineTo(11.2f, 7.8f);
                path.lineTo(12.4f, 8.8f);
                canvas.drawPath(path, paint);
                docOutline(canvas, 11.4f, 10.6f, 21.8f, 21.6f, 15.6f);
                canvas.drawLine(14.4f, 16.6f, 19.2f, 16.6f, paint);
                canvas.drawLine(14.4f, 18.8f, 18f, 18.8f, paint);
                break;
            case PDF_IMAGE:
                docOutline(canvas, 3f, 2.6f, 18.6f, 21.4f, 9.4f);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12.4f, 13.2f, 1.15f, paint);
                paint.setStyle(Paint.Style.STROKE);
                path.reset();
                path.moveTo(6.2f, 18.4f);
                path.lineTo(9.4f, 15f);
                path.lineTo(11.8f, 17.2f);
                path.lineTo(13.6f, 15.6f);
                path.lineTo(15.8f, 18.4f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(19.4f, 18.6f, 2.6f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(knockout);
                paint.setStrokeWidth(1.4f);
                canvas.drawLine(19.4f, 17.4f, 19.4f, 18.6f, paint);
                canvas.drawLine(19.4f, 18.6f, 20.4f, 18.6f, paint);
                break;
            case DATA:
                strokeRect(canvas, 2.6f, 4.2f, 21.4f, 19.8f, 2.2f);
                canvas.drawLine(2.6f, 9.4f, 21.4f, 9.4f, paint);
                canvas.drawLine(2.6f, 14.6f, 21.4f, 14.6f, paint);
                canvas.drawLine(9.4f, 4.2f, 9.4f, 19.8f, paint);
                canvas.drawLine(15.4f, 9.4f, 15.4f, 19.8f, paint);
                break;
            case UNIVERSAL:
                path.reset();
                path.moveTo(10.6f, 2.8f);
                path.lineTo(13.0f, 8.9f);
                path.lineTo(19.2f, 11.2f);
                path.lineTo(13.0f, 13.5f);
                path.lineTo(10.6f, 19.6f);
                path.lineTo(8.2f, 13.5f);
                path.lineTo(2.0f, 11.2f);
                path.lineTo(8.2f, 8.9f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(18.6f, 3.0f, 18.6f, 6.4f, paint);
                canvas.drawLine(16.9f, 4.7f, 20.3f, 4.7f, paint);
                break;
            case BATCH:
                strokeRect(canvas, 3.6f, 3.6f, 10.4f, 10.4f, 1.8f);
                strokeRect(canvas, 13.6f, 3.6f, 20.4f, 10.4f, 1.8f);
                strokeRect(canvas, 3.6f, 13.6f, 10.4f, 20.4f, 1.8f);
                paint.setStyle(Paint.Style.FILL);
                strokeRect(canvas, 13.6f, 13.6f, 20.4f, 20.4f, 1.8f);
                paint.setColor(knockout);
                paint.setStrokeWidth(1.5f);
                path.reset();
                path.moveTo(15.6f, 17.0f);
                path.lineTo(16.8f, 18.2f);
                path.lineTo(18.6f, 15.8f);
                canvas.drawPath(path, paint);
                paint.setColor(color);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case APPS:
                strokeRect(canvas, 3.4f, 3.4f, 10.2f, 10.2f, 1.8f);
                strokeRect(canvas, 13.8f, 3.4f, 20.6f, 10.2f, 1.8f);
                strokeRect(canvas, 3.4f, 13.8f, 10.2f, 20.6f, 1.8f);
                strokeRect(canvas, 13.8f, 13.8f, 20.6f, 20.6f, 1.8f);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(16.6f, 7.2f, 1.25f, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case INFO:
                canvas.drawCircle(12f, 12f, 9f, paint);
                canvas.drawLine(12f, 11f, 12f, 16.6f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 7.8f, 1.05f, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case HEART:
                path.reset();
                path.moveTo(12f, 20.2f);
                path.cubicTo(5.2f, 15.6f, 2.6f, 12.2f, 2.6f, 8.8f);
                path.cubicTo(2.6f, 5.6f, 5.0f, 3.7f, 7.6f, 3.7f);
                path.cubicTo(9.6f, 3.7f, 11.1f, 4.8f, 12f, 6.4f);
                path.cubicTo(12.9f, 4.8f, 14.4f, 3.7f, 16.4f, 3.7f);
                path.cubicTo(19.0f, 3.7f, 21.4f, 5.6f, 21.4f, 8.8f);
                path.cubicTo(21.4f, 12.2f, 18.8f, 15.6f, 12f, 20.2f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case SETTINGS:
                canvas.drawLine(3.2f, 6.6f, 20.8f, 6.6f, paint);
                canvas.drawLine(3.2f, 12f, 20.8f, 12f, paint);
                canvas.drawLine(3.2f, 17.4f, 20.8f, 17.4f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(8.6f, 6.6f, 3.1f, paint);
                canvas.drawCircle(15.4f, 12f, 3.1f, paint);
                canvas.drawCircle(7.4f, 17.4f, 3.1f, paint);
                paint.setColor(knockout);
                canvas.drawCircle(8.6f, 6.6f, 1.6f, paint);
                canvas.drawCircle(15.4f, 12f, 1.6f, paint);
                canvas.drawCircle(7.4f, 17.4f, 1.6f, paint);
                paint.setColor(color);
                break;
            case GUIDE:
                path.reset();
                path.moveTo(12f, 6.2f);
                path.cubicTo(9.8f, 4.6f, 6.4f, 4.2f, 3.2f, 4.8f);
                path.lineTo(3.2f, 18.4f);
                path.cubicTo(6.4f, 17.8f, 9.8f, 18.2f, 12f, 19.8f);
                path.cubicTo(14.2f, 18.2f, 17.6f, 17.8f, 20.8f, 18.4f);
                path.lineTo(20.8f, 4.8f);
                path.cubicTo(17.6f, 4.2f, 14.2f, 4.6f, 12f, 6.2f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(12f, 6.2f, 12f, 19.8f, paint);
                canvas.drawLine(5.8f, 8.6f, 9.4f, 8.9f, paint);
                canvas.drawLine(5.8f, 12.2f, 9.4f, 12.5f, paint);
                canvas.drawLine(14.6f, 8.9f, 18.2f, 8.6f, paint);
                canvas.drawLine(14.6f, 12.5f, 18.2f, 12.2f, paint);
                break;
            case TRASH:
                canvas.drawLine(4.4f, 7f, 19.6f, 7f, paint);
                path.reset();
                path.moveTo(9.4f, 7f);
                path.lineTo(9.4f, 4.6f);
                path.lineTo(14.6f, 4.6f);
                path.lineTo(14.6f, 7f);
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(6.4f, 7f);
                path.lineTo(7.4f, 20f);
                path.lineTo(16.6f, 20f);
                path.lineTo(17.6f, 7f);
                canvas.drawPath(path, paint);
                canvas.drawLine(10.2f, 10.6f, 10.5f, 16.6f, paint);
                canvas.drawLine(13.8f, 10.6f, 13.5f, 16.6f, paint);
                break;
            case SUN:
                canvas.drawCircle(12f, 12f, 4.1f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    float c0 = (float) Math.cos(a), s0 = (float) Math.sin(a);
                    canvas.drawLine(12f + c0 * 6.8f, 12f + s0 * 6.8f,
                            12f + c0 * 9.4f, 12f + s0 * 9.4f, paint);
                }
                break;
            case MOON: {
                path.reset();
                path.addCircle(12f, 12f, 8.4f, Path.Direction.CW);
                Path p2 = new Path();
                p2.addCircle(16.0f, 8.6f, 7.2f, Path.Direction.CW);
                path.op(p2, Path.Op.DIFFERENCE);
                canvas.drawPath(path, paint);
                break;
            }
            case CHEVRON:
                path.reset();
                path.moveTo(9.4f, 5.2f);
                path.lineTo(16.2f, 12f);
                path.lineTo(9.4f, 18.8f);
                canvas.drawPath(path, paint);
                break;
            case PLUS:
                canvas.drawLine(12f, 5f, 12f, 19f, paint);
                canvas.drawLine(5f, 12f, 19f, 12f, paint);
                break;
            case CLOSE:
                canvas.drawLine(6f, 6f, 18f, 18f, paint);
                canvas.drawLine(18f, 6f, 6f, 18f, paint);
                break;
            case CHECK:
                path.reset();
                path.moveTo(5f, 12.6f);
                path.lineTo(10f, 17.6f);
                path.lineTo(19.2f, 6.8f);
                canvas.drawPath(path, paint);
                break;
            case UP:
                canvas.drawLine(12f, 19.4f, 12f, 4.8f, paint);
                path.reset();
                path.moveTo(6.4f, 10.4f);
                path.lineTo(12f, 4.8f);
                path.lineTo(17.6f, 10.4f);
                canvas.drawPath(path, paint);
                break;
            case DOWN:
                canvas.drawLine(12f, 4.6f, 12f, 19.2f, paint);
                path.reset();
                path.moveTo(6.4f, 13.6f);
                path.lineTo(12f, 19.2f);
                path.lineTo(17.6f, 13.6f);
                canvas.drawPath(path, paint);
                break;
            case SHARE:
                canvas.drawLine(8.2f, 10.9f, 15.0f, 7.4f, paint);
                canvas.drawLine(8.2f, 13.1f, 15.0f, 16.6f, paint);
                canvas.drawCircle(6.2f, 12f, 2.5f, paint);
                canvas.drawCircle(17f, 6.4f, 2.5f, paint);
                canvas.drawCircle(17f, 17.6f, 2.5f, paint);
                break;
            case UPLOAD:
                canvas.drawLine(12f, 16f, 12f, 4.2f, paint);
                path.reset();
                path.moveTo(7f, 9.2f);
                path.lineTo(12f, 4.2f);
                path.lineTo(17f, 9.2f);
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(4.4f, 15.4f);
                path.lineTo(4.4f, 20f);
                path.lineTo(19.6f, 20f);
                path.lineTo(19.6f, 15.4f);
                canvas.drawPath(path, paint);
                break;
            case EXTRACT:
                canvas.drawLine(12f, 14.6f, 12f, 4.2f, paint);
                path.reset();
                path.moveTo(7f, 9.2f);
                path.lineTo(12f, 4.2f);
                path.lineTo(17f, 9.2f);
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(4.4f, 13.8f);
                path.lineTo(4.4f, 20f);
                path.lineTo(19.6f, 20f);
                path.lineTo(19.6f, 13.8f);
                canvas.drawPath(path, paint);
                break;
            case FOLDER:
                path.reset();
                path.moveTo(3f, 7.4f);
                path.lineTo(3f, 5.6f);
                path.cubicTo(3f, 4.7f, 3.7f, 4.2f, 4.6f, 4.2f);
                path.lineTo(9.2f, 4.2f);
                path.lineTo(11.4f, 6.6f);
                path.lineTo(19.4f, 6.6f);
                path.cubicTo(20.4f, 6.6f, 21f, 7.3f, 21f, 8.2f);
                path.lineTo(21f, 18.2f);
                path.cubicTo(21f, 19.2f, 20.3f, 19.8f, 19.4f, 19.8f);
                path.lineTo(4.6f, 19.8f);
                path.cubicTo(3.7f, 19.8f, 3f, 19.2f, 3f, 18.2f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case LOCK:
                strokeRect(canvas, 4.6f, 10.6f, 19.4f, 20.2f, 2.4f);
                path.reset();
                path.moveTo(7.8f, 10.6f);
                path.lineTo(7.8f, 7.6f);
                path.cubicTo(7.8f, 4.8f, 9.6f, 3.2f, 12f, 3.2f);
                path.cubicTo(14.4f, 3.2f, 16.2f, 4.8f, 16.2f, 7.6f);
                path.lineTo(16.2f, 10.6f);
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 15.2f, 1.35f, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case LICENSE:
                path.reset();
                path.moveTo(12f, 2.8f);
                path.lineTo(19.6f, 5.7f);
                path.lineTo(19.6f, 11.4f);
                path.cubicTo(19.6f, 15.9f, 16.4f, 19.3f, 12f, 21.2f);
                path.cubicTo(7.6f, 19.3f, 4.4f, 15.9f, 4.4f, 11.4f);
                path.lineTo(4.4f, 5.7f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(8.6f, 11.9f);
                path.lineTo(11.0f, 14.3f);
                path.lineTo(15.5f, 9.3f);
                canvas.drawPath(path, paint);
                break;
            default:
                break;
        }
        canvas.restore();
    }

    private void docOutline(Canvas canvas, float l, float t, float r, float b, float fold) {
        paint.setStyle(Paint.Style.STROKE);
        path.reset();
        path.moveTo(l, t);
        path.lineTo(fold, t);
        path.lineTo(r, t + (r - fold) * 0.95f);
        path.lineTo(r, b);
        path.lineTo(l, b);
        path.close();
        canvas.drawPath(path, paint);
        path.reset();
        path.moveTo(fold, t);
        path.lineTo(fold, t + (r - fold) * 0.95f);
        path.lineTo(r, t + (r - fold) * 0.95f);
        canvas.drawPath(path, paint);
    }

    private void drawBars(Canvas canvas, float startX, float centerY) {
        float[] h = {6.2f, 10.4f, 13.4f, 8.6f};
        for (int i = 0; i < h.length; i++) {
            float x = startX + i * 2.1f;
            canvas.drawLine(x, centerY - h[i] / 2f, x, centerY + h[i] / 2f, paint);
        }
    }

    private void strokeBars(Canvas canvas, float x, float top) {
        canvas.drawLine(x, top, x, top + 5f, paint);
        canvas.drawLine(x + 2.2f, top + 2.6f, x + 2.2f, top + 5.4f, paint);
        canvas.drawLine(x - 2.2f, top + 3f, x - 2.2f, top + 5f, paint);
    }

    private void strokeRect(Canvas canvas, float l, float t, float r, float b, float radius) {
        rect.set(l, t, r, b);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }
}
