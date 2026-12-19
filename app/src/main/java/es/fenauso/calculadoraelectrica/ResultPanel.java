package es.fenauso.calculadoraelectrica;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Presents compact calculation values in rows and keeps longer findings full width. */
final class ResultPanel extends LinearLayout {
    private CharSequence text = "";
    private int color = 0xff16324f;
    private boolean selectable;

    ResultPanel(Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    void setText(CharSequence value) {
        text = value == null ? "" : value;
        render();
    }

    CharSequence getText() {
        return text;
    }

    void setTextColor(int value) {
        if (color == value) return;
        color = value;
        render();
    }

    void setTextIsSelectable(boolean value) {
        selectable = value;
    }

    private void render() {
        removeAllViews();
        String plain = text.toString();
        int start = 0;
        while (start < plain.length()) {
            int end = plain.indexOf('\n', start);
            if (end < 0) end = plain.length();
            if (end > start) addLine(start, end, plain);
            start = end + 1;
        }
    }

    private void addLine(int start, int end, String plain) {
        int colon = plain.indexOf(':', start);
        boolean wide = getResources().getConfiguration().screenWidthDp >= 360
                && getResources().getConfiguration().fontScale <= 1.25f;
        String value = colon > start && colon < end ? plain.substring(colon + 1, end).trim() : "";
        // Keep narrative, warnings and formulas as full-width paragraphs.
        boolean compact = wide && colon - start <= 37 && value.length() <= 29
                && (!value.isEmpty() && (Character.isDigit(value.charAt(0)) || value.charAt(0) == '−'
                || value.charAt(0) == '-' || value.charAt(0) == '≤' || value.charAt(0) == '≥'));
        if (!compact) {
            addView(cell(text.subSequence(start, end)));
            return;
        }
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(0x0d16324f);
        TextView label = cell(text.subSequence(start, colon + 1));
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        int valueStart = colon + 1;
        while (valueStart < end && Character.isWhitespace(plain.charAt(valueStart))) valueStart++;
        TextView number = cell(text.subSequence(valueStart, end));
        number.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.addView(label, new LayoutParams(0, -2, 1.35f));
        row.addView(number, new LayoutParams(0, -2, 1));
        LayoutParams params = new LayoutParams(-1, -2);
        params.bottomMargin = dp(2);
        addView(row, params);
    }

    private TextView cell(CharSequence value) {
        TextView cell = new TextView(getContext());
        cell.setText(value);
        cell.setTextSize(15);
        cell.setTextColor(color);
        cell.setTextIsSelectable(selectable);
        cell.setPadding(dp(6), dp(6), dp(6), dp(6));
        return cell;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
