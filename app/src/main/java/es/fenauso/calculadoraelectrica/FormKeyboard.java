package es.fenauso.calculadoraelectrica;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;

final class FormKeyboard {
    private final View form;
    private final LinearLayout keyboard;
    private final List<EditText> fields = new ArrayList<>();
    private EditText active;

    private FormKeyboard(Activity activity, View form) {
        this.form = form;
        keyboard = new LinearLayout(activity);
        keyboard.setOrientation(LinearLayout.VERTICAL);
        keyboard.setBackgroundColor(0xffe6edf7);
        keyboard.setVisibility(View.GONE);
        String[][] keys = {{"7","8","9","⌫"}, {"4","5","6","−"}, {"1","2","3",","}, {"Cerrar","0",".","Tab ↹"}};
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(activity);
            for (String key : rowKeys) {
                Button button = new Button(activity);
                button.setText(key);
                button.setAllCaps(false);
                button.setTextColor(0xff16324f);
                button.setTextSize(15);
                button.setMinWidth(0);
                button.setMinimumWidth(0);
                button.setPadding(0, 0, 0, 0);
                button.setFocusable(false);
                button.setBackgroundTintList(ColorStateList.valueOf(Color.WHITE));
                if (key.equals("⌫")) button.setContentDescription("Borrar carácter");
                if (key.equals("Tab ↹")) button.setContentDescription("Tab, siguiente campo");
                button.setOnClickListener(v -> type(key));
                int height = Math.round(44 * activity.getResources().getDisplayMetrics().density);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, height, 1);
                params.setMargins(2, 2, 2, 2);
                row.addView(button, params);
            }
            keyboard.addView(row);
        }
        collect(form);
        for (EditText field : fields) {
            boolean numeric = (field.getInputType() & android.text.InputType.TYPE_MASK_CLASS)
                    == android.text.InputType.TYPE_CLASS_NUMBER;
            if (numeric) field.setShowSoftInputOnFocus(false);
            field.setOnFocusChangeListener((view, focused) -> {
                if (focused && numeric) open(field);
                else if (active == field) close();
            });
            if (numeric) field.setOnClickListener(v -> open(field));
            field.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode != KeyEvent.KEYCODE_TAB) return false;
                if (event.getAction() == KeyEvent.ACTION_DOWN) next(field, event.isShiftPressed() ? -1 : 1);
                return true;
            });
        }
    }

    static View attach(Activity activity, View form) {
        return new FormKeyboard(activity, form).keyboard;
    }

    static void recess(EditText field) {
        float density = field.getResources().getDisplayMetrics().density;
        GradientDrawable surface = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xffdce5ef, 0xfff4f7fb, 0xfff8fafd});
        surface.setCornerRadius(8 * density);
        surface.setStroke(Math.max(1, Math.round(density)), 0xffb5c3d3);
        field.setBackground(surface);
        int inset = Math.round(10 * density);
        field.setPaddingRelative(inset, Math.round(5 * density), inset, Math.round(5 * density));
        field.setMinimumHeight(Math.round(44 * density));
    }

    private void collect(View view) {
        if (view instanceof EditText) fields.add((EditText) view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i));
        }
    }

    private void open(EditText field) {
        active = field;
        keyboard.setVisibility(View.VISIBLE);
        field.post(() -> {
            Rect bounds = new Rect();
            field.getDrawingRect(bounds);
            field.requestRectangleOnScreen(bounds, false);
        });
    }

    private void close() {
        keyboard.setVisibility(View.GONE);
        active = null;
    }

    private void next(EditText field, int step) {
        for (int at = fields.indexOf(field) + step; at >= 0 && at < fields.size(); at += step) {
            EditText candidate = fields.get(at);
            if (candidate.isShown() && candidate.isEnabled() && candidate.requestFocus()) return;
        }
        field.clearFocus();
        close();
    }

    private void type(String key) {
        EditText field = active;
        if (field == null) return;
        if (key.equals("Cerrar")) {
            close();
            return;
        }
        if (key.equals("Tab ↹")) {
            next(field, 1);
            return;
        }
        Editable text = field.getText();
        int anchor = field.getSelectionStart(), cursor = field.getSelectionEnd();
        int start = anchor < 0 || cursor < 0 ? text.length() : Math.min(anchor, cursor);
        int end = anchor < 0 || cursor < 0 ? text.length() : Math.max(anchor, cursor);
        if (key.equals("⌫")) {
            if (start == end && start > 0) start--;
            text.delete(start, end);
        } else if (key.equals("−")) {
            if (text.length() > 0 && text.charAt(0) == '-') text.delete(0, 1);
            else text.insert(0, "-");
        } else {
            text.replace(start, end, key);
        }
    }
}
