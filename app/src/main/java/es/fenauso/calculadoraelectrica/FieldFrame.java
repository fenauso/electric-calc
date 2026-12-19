package es.fenauso.calculadoraelectrica;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;

final class FieldFrame extends LinearLayout {
    FieldFrame(Context context) {
        super(context);
        setOrientation(VERTICAL);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(0xfffcfdff);
        outline.setCornerRadius(dp(10));
        outline.setStroke(dp(1), 0xff8296ac);
        setBackground(outline);
        setPadding(dp(9), dp(3), dp(9), dp(8));
    }

    private int dp(int size) {
        return Math.max(1, Math.round(size * getResources().getDisplayMetrics().density));
    }
}
