package app.carrules;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small helpers for building the screens in code, all coloured from the current {@link Palette}. */
final class Ui {
    static final int PRIMARY = 0;
    static final int OUTLINE = 1;
    static final int WARN = 2;
    static final int DANGER = 3;

    private Ui() {}

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** Colours the window and the system bars to match the palette. */
    static void window(Activity activity, Palette p) {
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(p.bg));
        activity.getWindow().setStatusBarColor(p.bg);
        activity.getWindow().setNavigationBarColor(p.bg);
        int flags = activity.getWindow().getDecorView().getSystemUiVisibility();
        if (p.dark) {
            flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        activity.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    static GradientDrawable box(Context context, int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(context, radiusDp));
        if (strokeDp > 0) d.setStroke(Math.max(1, dp(context, strokeDp)), stroke);
        return d;
    }

    static TextView text(Context context, String value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    /** A small upper-case heading above a group of fields. */
    static TextView heading(Context context, Palette p, String value) {
        TextView view = text(context, value, 11, p.muted, true);
        view.setLetterSpacing(0.08f);
        return view;
    }

    /** A label above a field. */
    static TextView fieldLabel(Context context, Palette p, String value) {
        TextView view = text(context, value, 12, p.muted, false);
        view.setPadding(0, dp(context, 10), 0, dp(context, 4));
        return view;
    }

    /** Dims a view slightly while it is pressed. */
    static void pressable(View view) {
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.setAlpha(0.75f);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.setAlpha(1f);
            }
            return false;
        });
    }

    static TextView button(Context context, Palette p, String label, int kind, View.OnClickListener listener) {
        TextView view = text(context, label, 14, p.text, true);
        int fill;
        int stroke;
        int ink;
        switch (kind) {
            case PRIMARY:
                fill = p.accent;
                stroke = p.accent;
                ink = p.onAccent;
                break;
            case WARN:
                fill = p.warn;
                stroke = p.warn;
                ink = p.bg;
                break;
            case DANGER:
                fill = Color.TRANSPARENT;
                stroke = p.danger;
                ink = p.danger;
                break;
            default:
                fill = Color.TRANSPARENT;
                stroke = p.line2;
                ink = p.text;
                break;
        }
        view.setTextColor(ink);
        view.setBackground(box(context, fill, stroke, 1.5f, 10));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setLetterSpacing(0.05f);
        view.setMinHeight(dp(context, 44));
        view.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        view.setOnClickListener(listener);
        pressable(view);
        return view;
    }

    static EditText field(Context context, Palette p) {
        EditText edit = new EditText(context);
        edit.setSingleLine(true);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        edit.setTextColor(p.text);
        edit.setHintTextColor(p.muted);
        edit.setBackground(box(context, p.input, p.line2, 1f, 8));
        edit.setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8));
        edit.setMinHeight(dp(context, 44));
        // Keeps the keyboard from taking over the whole screen in landscape.
        edit.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        edit.setInputType(InputType.TYPE_CLASS_TEXT);
        return edit;
    }

    /** A rounded panel that groups related content, with a gap below it. */
    static LinearLayout card(Context context, Palette p) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(context, p.panel, p.line, 1f, 14));
        int pad = dp(context, 14);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(context, 10);
        card.setLayoutParams(lp);
        return card;
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    /** A row of labelled choices where exactly one is selected, for example AUTO / LIGHT / DARK. */
    static final class Segmented extends LinearLayout {
        interface OnChange {
            void changed(int index);
        }

        private final Palette p;
        private final TextView[] cells;
        private int selected;

        Segmented(Context context, Palette p, String[] labels, int selected, OnChange onChange) {
            super(context);
            this.p = p;
            this.selected = selected;
            setOrientation(HORIZONTAL);
            setBackground(box(context, p.input, p.line2, 1f, 10));
            setPadding(dp(context, 3), dp(context, 3), dp(context, 3), dp(context, 3));
            cells = new TextView[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final int index = i;
                TextView cell = text(context, labels[i], 12, p.text, true);
                cell.setGravity(Gravity.CENTER);
                cell.setSingleLine(true);
                cell.setLetterSpacing(0.05f);
                cell.setMinHeight(dp(context, 38));
                cell.setPadding(dp(context, 10), 0, dp(context, 10), 0);
                cell.setOnClickListener(v -> {
                    select(index);
                    if (onChange != null) onChange.changed(index);
                });
                cells[i] = cell;
                addView(cell, weight(1f));
            }
            paint();
        }

        int selected() {
            return selected;
        }

        void select(int index) {
            selected = index;
            paint();
        }

        private void paint() {
            for (int i = 0; i < cells.length; i++) {
                boolean on = i == selected;
                cells[i].setTextColor(on ? p.onAccent : p.muted);
                cells[i].setBackground(on ? box(getContext(), p.accent, p.accent, 0, 8) : null);
            }
        }
    }

    /** A number with minus and plus buttons, used for seconds. Steps get bigger as the number grows. */
    static final class Stepper extends LinearLayout {
        interface OnChange {
            void changed(int value);
        }

        private final TextView valueView;
        private final String unit;
        private final int min;
        private final int max;
        private final OnChange onChange;
        private int value;

        Stepper(Context context, Palette p, int value, int min, int max, String unit, OnChange onChange) {
            super(context);
            this.value = value;
            this.min = min;
            this.max = max;
            this.unit = unit;
            this.onChange = onChange;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);

            TextView minus = button(context, p, "–", OUTLINE, v -> bump(-1));
            minus.setPadding(dp(context, 12), 0, dp(context, 12), 0);
            addView(minus);

            valueView = text(context, "", 15, p.text, true);
            valueView.setGravity(Gravity.CENTER);
            valueView.setMinWidth(dp(context, 56));
            addView(valueView);

            TextView plus = button(context, p, "+", OUTLINE, v -> bump(1));
            plus.setPadding(dp(context, 12), 0, dp(context, 12), 0);
            addView(plus);
            show();
        }

        int value() {
            return value;
        }

        private void bump(int direction) {
            int base = direction > 0 ? value : value - 1;
            int step = base < 10 ? 1 : base < 60 ? 5 : 30;
            int next = value + direction * step;
            // Land on tidy numbers when stepping across a boundary.
            if (direction > 0 && value < 10 && next > 10) next = 10;
            value = Math.max(min, Math.min(max, next));
            show();
            if (onChange != null) onChange.changed(value);
        }

        void setValue(int newValue) {
            value = Math.max(min, Math.min(max, newValue));
            show();
        }

        private void show() {
            valueView.setText(value + unit);
        }
    }
}
