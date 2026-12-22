package app.carrules;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A view that draws one line icon from {@link Icons} in a given colour. */
final class IconView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String name;

    IconView(Context context, String name, int color) {
        super(context);
        this.name = name;
        paint.setColor(color);
    }

    void set(String newName, int color) {
        name = newName;
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        Icons.draw(canvas, name, (getWidth() - size) / 2f, (getHeight() - size) / 2f, size, paint);
    }
}
