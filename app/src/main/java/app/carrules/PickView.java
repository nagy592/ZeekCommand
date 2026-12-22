package app.carrules;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** A small choice tile used in the editor: group icon and keyword. Locked choices are dimmed and cannot be picked. */
final class PickView extends View {
    private final Palette p;
    private final String icon;
    private final String label;
    private final boolean locked;
    private boolean chosen;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    PickView(Context context, Palette p, String icon, String label, boolean locked, boolean chosen) {
        super(context);
        this.p = p;
        this.icon = icon;
        this.label = label;
        this.locked = locked;
        this.chosen = chosen;
        stroke.setStyle(Paint.Style.STROKE);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);
        setContentDescription(label + (locked ? ", not available yet" : chosen ? ", selected" : ""));
    }

    boolean isLocked() {
        return locked;
    }

    void setChosen(boolean value) {
        chosen = value;
        invalidate();
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        setAlpha(pressed ? 0.8f : 1f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float d = getResources().getDisplayMetrics().density;
        box.set(1.5f * d, 1.5f * d, getWidth() - 1.5f * d, getHeight() - 1.5f * d);
        float radius = 10 * d;

        fill.setColor(chosen ? p.selected : p.input);
        canvas.drawRoundRect(box, radius, radius, fill);
        stroke.setColor(chosen ? p.accent : p.line2);
        stroke.setStrokeWidth(chosen ? 2 * d : d);
        canvas.drawRoundRect(box, radius, radius, stroke);

        int ink = locked ? p.line2 : chosen ? p.accent : p.muted;
        float iconSize = Math.min(24 * d, box.height() * 0.42f);
        textPaint.setTextSize(11 * d);
        textPaint.setColor(locked ? p.line2 : chosen ? p.text : p.muted);
        float maxWidth = box.width() - 8 * d;
        while (textPaint.measureText(label) > maxWidth && textPaint.getTextSize() > 8 * d) {
            textPaint.setTextSize(textPaint.getTextSize() - 0.5f * d);
        }
        String text = TextUtils.ellipsize(label, textPaint, maxWidth, TextUtils.TruncateAt.END).toString();

        float textHeight = textPaint.getFontMetrics().descent - textPaint.getFontMetrics().ascent;
        float block = iconSize + 3 * d + textHeight;
        float y = box.top + (box.height() - block) / 2f;
        iconPaint.setColor(ink);
        Icons.draw(canvas, icon, box.centerX() - iconSize / 2f, y, iconSize, iconPaint);
        canvas.drawText(text, box.centerX(), y + iconSize + 3 * d - textPaint.getFontMetrics().ascent, textPaint);

        if (locked) {
            float s = 12 * d;
            Icons.draw(canvas, Icons.LOCK, box.right - s - 5 * d, box.top + 5 * d, s, iconPaint);
        }
    }
}
