package app.carrules;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.MotionEvent;
import android.view.View;

/** A colour wheel: the angle picks the colour, the distance from the middle how strong it is. */
final class ColourWheel extends View {
    interface OnPick {
        /** {@code done} is true when the finger lifts. */
        void picked(int colour, boolean done);
    }

    private final Paint hues = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final OnPick onPick;
    private final float[] hsv = new float[3];

    ColourWheel(Context context, int colour, OnPick onPick) {
        super(context);
        this.onPick = onPick;
        Color.colorToHSV(colour, hsv);
        ring.setStyle(Paint.Style.STROKE);
        setContentDescription("Colour wheel");
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = radius();
        if (radius <= 0) return;
        int[] colours = new int[7];
        for (int i = 0; i < colours.length; i++) colours[i] = Color.HSVToColor(new float[] {(i % 6) * 60f, 1f, 1f});
        hues.setShader(new SweepGradient(cx, cy, colours, null));
        white.setShader(new RadialGradient(cx, cy, radius, Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    private float radius() {
        return Math.min(getWidth(), getHeight()) / 2f - Ui.dp(getContext(), 8);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = radius();
        canvas.drawCircle(cx, cy, radius, hues);
        canvas.drawCircle(cx, cy, radius, white);
        double angle = Math.toRadians(hsv[0]);
        float x = cx + (float) Math.cos(angle) * radius * hsv[1];
        float y = cy + (float) Math.sin(angle) * radius * hsv[1];
        float dot = Ui.dp(getContext(), 7);
        ring.setStrokeWidth(Ui.dp(getContext(), 3));
        ring.setColor(Color.BLACK);
        canvas.drawCircle(x, y, dot, ring);
        ring.setStrokeWidth(Ui.dp(getContext(), 1.5f));
        ring.setColor(Color.WHITE);
        canvas.drawCircle(x, y, dot, ring);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) return true;
        // Otherwise the surrounding list scrolls while choosing.
        getParent().requestDisallowInterceptTouchEvent(true);
        float radius = radius();
        float dx = event.getX() - getWidth() / 2f;
        float dy = event.getY() - getHeight() / 2f;
        float hue = (float) Math.toDegrees(Math.atan2(dy, dx));
        hsv[0] = hue < 0 ? hue + 360f : hue;
        hsv[1] = radius <= 0 ? 0f : Math.min(1f, (float) Math.hypot(dx, dy) / radius);
        hsv[2] = 1f;
        invalidate();
        onPick.picked(Color.HSVToColor(hsv), action == MotionEvent.ACTION_UP);
        return true;
    }
}
