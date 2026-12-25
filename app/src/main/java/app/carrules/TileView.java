package app.carrules;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import app.carrules.core.Tint;

/**
 * One rule as a flat rectangle in the car's own app-icon style: a solid-colour icon badge with a
 * single label underneath. The whole tile is the on/off button; it greys out when the rule is off.
 */
final class TileView extends View {
    private final Palette p;
    private final String icon;
    private final String label;
    private final boolean on;
    private final int conditionCount;
    private final boolean editing;
    /** This tile's own colour, or 0 to use the scheme's. */
    private final int accent;
    private final int selected;
    private final int onAccent;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF badgeBox = new RectF();

    TileView(Context context, Palette p, String icon, String label,
             boolean on, int conditionCount, boolean editing) {
        this(context, p, icon, label, on, conditionCount, editing, 0);
    }

    TileView(Context context, Palette p, String icon, String label,
             boolean on, int conditionCount, boolean editing, int colour) {
        super(context);
        this.accent = colour == 0 ? p.accent : colour;
        this.selected = colour == 0 ? p.selected : Tint.mix(p.panel, colour, 0.13f);
        this.onAccent = colour == 0 ? p.onAccent : Tint.inkFor(colour);
        this.p = p;
        this.icon = icon;
        this.label = label;
        this.on = on;
        this.conditionCount = conditionCount;
        this.editing = editing;
        // Needed for the soft shadow under the tile.
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setContentDescription(label + (on ? ", on" : ", off"));
        stroke.setStyle(Paint.Style.STROKE);
        labelPaint.setTypeface(Typeface.DEFAULT_BOLD);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        setAlpha(pressed ? 0.8f : 1f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        float w = getWidth();
        float h = getHeight();
        float inset = 3 * density;
        box.set(inset, inset, w - inset, h - inset - 2 * density);
        float radius = Math.min(14 * density, box.height() * 0.2f);

        // Soft shadow.
        shadowPaint.setColor(on ? selected : p.panel);
        shadowPaint.setShadowLayer(5 * density, 0, 2 * density, p.shadow);
        canvas.drawRoundRect(box, radius, radius, shadowPaint);

        // Body: a flat fill, no gradient or texture, closer to the car's own app-grid tiles.
        fill.setColor(on ? selected : p.panel);
        canvas.drawRoundRect(box, radius, radius, fill);

        // Border.
        if (editing) {
            stroke.setColor(p.warn);
            stroke.setStrokeWidth(2 * density);
        } else if (on) {
            stroke.setColor(accent);
            stroke.setStrokeWidth(1.5f * density);
        } else {
            stroke.setColor(p.line);
            stroke.setStrokeWidth(density);
        }
        canvas.drawRoundRect(box, radius, radius, stroke);

        // Content: a solid-colour icon badge with one label underneath, centred as a block.
        float maxWidth = box.width() * 0.9f;

        float badgeSize = clamp(box.height() * 0.42f, 28 * density, 64 * density);
        float badgeRadius = badgeSize * 0.32f;
        float labelSize = clamp(box.height() * 0.13f, 10 * density, 18 * density);

        labelPaint.setColor(on ? p.text : p.muted);
        labelPaint.setTextSize(labelSize);
        while (labelPaint.measureText(label) > maxWidth && labelPaint.getTextSize() > 8 * density) {
            labelPaint.setTextSize(labelPaint.getTextSize() - 0.5f * density);
        }
        String labelText = TextUtils.ellipsize(label, labelPaint, maxWidth, TextUtils.TruncateAt.END).toString();

        float gap = 8 * density;
        float labelHeight = labelPaint.getFontMetrics().descent - labelPaint.getFontMetrics().ascent;
        float block = badgeSize + gap + labelHeight;
        float y = box.top + (box.height() - block) / 2f;
        float cx = box.centerX();

        badgeBox.set(cx - badgeSize / 2f, y, cx + badgeSize / 2f, y + badgeSize);
        badgePaint.setColor(on ? accent : p.muted);
        canvas.drawRoundRect(badgeBox, badgeRadius, badgeRadius, badgePaint);

        iconPaint.setColor(on ? onAccent : Tint.inkFor(p.muted));
        float iconSize = badgeSize * 0.56f;
        Icons.draw(canvas, icon, cx - iconSize / 2f, y + (badgeSize - iconSize) / 2f, iconSize, iconPaint);

        y += badgeSize + gap;
        canvas.drawText(labelText, cx, y - labelPaint.getFontMetrics().ascent, labelPaint);

        // Condition dots: one dot per condition the rule has (none when it always runs).
        if (conditionCount > 0) {
            float dot = 5 * density;
            float dotGap = 4 * density;
            float totalWidth = conditionCount * dot + (conditionCount - 1) * dotGap;
            float cy = box.top + 6 * density + 7 * density;
            float startX = box.right - 6 * density - totalWidth + dot / 2f;
            dotPaint.setColor(p.muted);
            for (int i = 0; i < conditionCount; i++) {
                canvas.drawCircle(startX + i * (dot + dotGap), cy, dot / 2f, dotPaint);
            }
        }

        // Pencil badge in edit mode.
        if (editing) {
            float d = 20 * density;
            float bx = box.left + 6 * density;
            float by = box.top + 6 * density;
            fill.setColor(p.warn);
            canvas.drawCircle(bx + d / 2f, by + d / 2f, d / 2f, fill);
            iconPaint.setColor(p.bg);
            Icons.draw(canvas, Icons.EDIT, bx + d * 0.18f, by + d * 0.18f, d * 0.64f, iconPaint);
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
