package es.fenauso.calculadoraelectrica;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

/** Reserves space for every unit symbol and for the disclosure arrow. */
final class UnitSelector extends Spinner {
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int preferredWidth;

    UnitSelector(Context context, String[] choices) {
        super(context);
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(0xfff8fbfc);
        surface.setCornerRadius(dp(6));
        surface.setStroke(dp(1), 0xff9aafb9);
        setBackground(surface);
        setPaddingRelative(dp(8), 0, dp(22), 0);
        setWillNotDraw(false);
        arrow.setColor(0xff385463);

        TextView sample = unitText(context);
        float longest = 0;
        for (String unit : choices) longest = Math.max(longest, sample.getPaint().measureText(unit));
        preferredWidth = (int) Math.ceil(longest) + getPaddingStart() + getPaddingEnd() + dp(2);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, choices) {
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                TextView label = recycled instanceof TextView ? (TextView) recycled : unitText(getContext());
                label.setText(getItem(position));
                return label;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        setAdapter(adapter);
    }

    int preferredWidth() {
        return preferredWidth;
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float x = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? dp(11) : getWidth() - dp(11);
        float y = getHeight() / 2f;
        Path caret = new Path();
        caret.moveTo(x - dp(4), y - dp(2));
        caret.lineTo(x + dp(4), y - dp(2));
        caret.lineTo(x, y + dp(3));
        caret.close();
        canvas.drawPath(caret, arrow);
    }

    private static TextView unitText(Context context) {
        TextView label = new TextView(context);
        label.setTextSize(16);
        label.setTextColor(0xff16324f);
        label.setSingleLine(true);
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        label.setPadding(0, 0, 0, 0);
        return label;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
