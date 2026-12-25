package com.kongzan.formatmaster.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** 自动换行的横向流式布局（选项胶囊、标签用）。 */
public class FlowLayout extends ViewGroup {

    private int hGap, vGap;

    public FlowLayout(Context context) {
        super(context);
        init(context);
    }

    public FlowLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context c) {
        hGap = Ui.dpI(c, 8);
        vGap = Ui.dpI(c, 8);
    }

    public void setGaps(int horizontal, int vertical) {
        hGap = horizontal;
        vGap = vertical;
        requestLayout();
    }

    // ViewGroup 默认的 generateDefaultLayoutParams() 返回 null，直接 addView(child) 会抛
    // IllegalArgumentException；而且 measureChildWithMargins 要求 MarginLayoutParams。
    // 这里补齐默认 LP 与校验，裸 addView 也能正常工作。
    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams p) {
        if (p instanceof MarginLayoutParams) {
            return new MarginLayoutParams((MarginLayoutParams) p);
        }
        return new MarginLayoutParams(p);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new MarginLayoutParams(getContext(), attrs);
    }

    @Override
    protected boolean checkLayoutParams(LayoutParams p) {
        return p instanceof MarginLayoutParams;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int maxW = widthMode == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : Math.max(0, widthSize - getPaddingLeft() - getPaddingRight());
        int x = 0, y = 0, rowH = 0, maxRowW = 0;
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
            int cw = child.getMeasuredWidth() + marginH(child);
            int ch = child.getMeasuredHeight() + marginV(child);
            if (x > 0 && x + cw > maxW) {
                maxRowW = Math.max(maxRowW, x - hGap);
                x = 0;
                y += rowH + vGap;
                rowH = 0;
            }
            x += cw + hGap;
            rowH = Math.max(rowH, ch);
        }
        if (x > 0) maxRowW = Math.max(maxRowW, x - hGap);
        int totalH = y + rowH + getPaddingTop() + getPaddingBottom();
        int totalW = maxRowW + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(resolveSize(totalW, widthMeasureSpec), resolveSize(totalH, heightMeasureSpec));
    }

    private int marginH(View v) {
        LayoutParams p = v.getLayoutParams();
        if (p instanceof MarginLayoutParams) {
            MarginLayoutParams m = (MarginLayoutParams) p;
            return m.leftMargin + m.rightMargin;
        }
        return 0;
    }

    private int marginV(View v) {
        LayoutParams p = v.getLayoutParams();
        if (p instanceof MarginLayoutParams) {
            MarginLayoutParams m = (MarginLayoutParams) p;
            return m.topMargin + m.bottomMargin;
        }
        return 0;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int maxW = r - l - getPaddingLeft() - getPaddingRight();
        int x = 0, y = getPaddingTop(), rowH = 0;
        int count = getChildCount();
        for (int i = 0; i < count; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams p = child.getLayoutParams();
            int lm = 0, tm = 0, rm = 0, bm = 0;
            if (p instanceof MarginLayoutParams) {
                MarginLayoutParams m = (MarginLayoutParams) p;
                lm = m.leftMargin; tm = m.topMargin; rm = m.rightMargin; bm = m.bottomMargin;
            }
            int cw = child.getMeasuredWidth() + lm + rm;
            int ch = child.getMeasuredHeight() + tm + bm;
            if (x > 0 && x + cw > maxW) {
                x = 0;
                y += rowH + vGap;
                rowH = 0;
            }
            int left = getPaddingLeft() + x + lm;
            child.layout(left, y + tm, left + child.getMeasuredWidth(), y + tm + child.getMeasuredHeight());
            x += cw + hGap;
            rowH = Math.max(rowH, ch);
        }
    }
}
