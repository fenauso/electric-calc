package es.fenauso.calculadoraelectrica;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;

final class FieldFrame extends LinearLayout {
    static final int CONTROL_HEIGHT_DP = 44;
    static final int UNIT_WIDTH_DP = 80;
    private final Paint rule;
    private final boolean controlsAligned;

    FieldFrame(Context context) {
        this(context, false, true);
    }

    FieldFrame(Context context, boolean linked) {
        this(context, linked, true);
    }

    FieldFrame(Context context, boolean linked, boolean controlsAligned) {
        super(context);
        this.controlsAligned = controlsAligned;
        setOrientation(VERTICAL);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(linked ? 0xffeef4f7 : 0xfffcfdff);
        outline.setCornerRadius(dp(8));
        outline.setStroke(dp(1), linked ? 0xff9aafb9 : 0xffa4b3c2);
        setBackground(outline);
        setPadding(dp(8), dp(3), dp(8), dp(6));
        rule = linked ? new Paint(Paint.ANTI_ALIAS_FLAG) : null;
        if (rule != null) {
            rule.setColor(0xff7898a4);
            rule.setStrokeWidth(dp(1));
            setWillNotDraw(false);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (rule != null) {
            float inset = dp(8);
            canvas.drawLine(inset, dp(1), getWidth() - inset, dp(1), rule);
            canvas.drawLine(inset, getHeight() - dp(1), getWidth() - inset, getHeight() - dp(1), rule);
        }
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!controlsAligned || getChildCount() < 2) return;
        View control = getChildAt(getChildCount() - 1);
        int target = getHeight() - getPaddingBottom();
        if (control.getVisibility() == VISIBLE && target > control.getBottom()) {
            control.offsetTopAndBottom(target - control.getBottom());
        }
    }

    private int dp(int size) {
        return Math.max(1, Math.round(size * getResources().getDisplayMetrics().density));
    }
}
