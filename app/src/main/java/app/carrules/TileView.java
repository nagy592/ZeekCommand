package app.carrules;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import app.carrules.core.Tint;

/**
 * One rule as a frameless tile ("Glow"): when on, the tile's colour glows from behind its icon and fades out
 * towards the edges, with the rule's name in bold underneath. When off, it drops back to a faint grey plate.
 * The whole tile is the on/off button.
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

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    TileView(Context context, Palette p, String icon, String label,
             boolean on, int conditionCount, boolean editing) {
        this(context, p, icon, label, on, conditionCount, editing, 0);
    }

    TileView(Context context, Palette p, String icon, String label,
             boolean on, int conditionCount, boolean editing, int colour) {
        super(context);
        this.accent = colour == 0 ? p.accent : colour;
        this.p = p;
        this.icon = icon;
        this.label = label;
        this.on = on;
        this.conditionCount = conditionCount;
        this.editing = editing;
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
        box.set(inset, inset, w - inset, h - inset);
        float radius = Math.min(16 * density, box.height() * 0.2f);
        float cx = box.centerX();

        // Body: no frame. When on, the tile's colour glows in a circle from behind the icon and has faded away
        // before it reaches any edge, top and bottom as well as the sides; when off, only a faint plate shows.
        if (on) {
            float glowY = box.top + box.height() * 0.42f;
            float glowR = Math.min(box.width(), box.height()) * 0.62f;
            int strong = Color.argb(p.dark ? 115 : 75, Color.red(accent), Color.green(accent), Color.blue(accent));
            int soft = Color.argb(p.dark ? 23 : 18, Color.red(accent), Color.green(accent), Color.blue(accent));
            int none = Color.argb(0, Color.red(accent), Color.green(accent), Color.blue(accent));
            fill.setShader(new RadialGradient(cx, glowY, glowR, new int[] {strong, soft, none},
                    new float[] {0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(box, radius, radius, fill);
            fill.setShader(null);
        } else {
            fill.setShader(null);
            fill.setColor(p.panel);
            fill.setAlpha(p.dark ? 70 : 150);
            canvas.drawRoundRect(box, radius, radius, fill);
            fill.setAlpha(255);
        }

        if (editing) {
            stroke.setColor(p.warn);
            stroke.setStrokeWidth(1.5f * density);
            canvas.drawRoundRect(box, radius, radius, stroke);
        }

        // Content: the icon on its own (no badge) above one bold name, centred as a block.
        float maxWidth = box.width() * 0.9f;
        float iconSize = clamp(box.height() * 0.30f, 22 * density, 46 * density);
        float labelSize = clamp(box.height() * 0.13f, 10 * density, 18 * density);

        labelPaint.setColor(on ? p.text : p.muted);
        labelPaint.setTextSize(labelSize);
        while (labelPaint.measureText(label) > maxWidth && labelPaint.getTextSize() > 8 * density) {
            labelPaint.setTextSize(labelPaint.getTextSize() - 0.5f * density);
        }
        String labelText = TextUtils.ellipsize(label, labelPaint, maxWidth, TextUtils.TruncateAt.END).toString();

        float gap = 8 * density;
        float labelHeight = labelPaint.getFontMetrics().descent - labelPaint.getFontMetrics().ascent;
        float block = iconSize + gap + labelHeight;
        float y = box.top + (box.height() - block) / 2f;

        iconPaint.setColor(on ? iconColour() : p.muted);
        Icons.draw(canvas, icon, cx - iconSize / 2f, y, iconSize, iconPaint);

        y += iconSize + gap;
        canvas.drawText(labelText, cx, y - labelPaint.getFontMetrics().ascent, labelPaint);

        // Condition dots: one dot per condition the rule has (none when it always runs).
        if (conditionCount > 0) {
            float dot = 5 * density;
            float dotGap = 4 * density;
            float totalWidth = conditionCount * dot + (conditionCount - 1) * dotGap;
            float cy = box.top + 6 * density + 7 * density;
            float startX = box.right - 8 * density - totalWidth + dot / 2f;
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

    /** The tile's colour, lightened on dark screens and deepened on light ones until it reads well. */
    private int iconColour() {
        int base = p.dark ? Tint.mix(accent, Color.WHITE, 0.35f) : Tint.mix(accent, Color.BLACK, 0.2f);
        return Tint.readableOn(base, p.bg, 4.5);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
