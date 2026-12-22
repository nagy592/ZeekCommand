package app.carrules;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;

/**
 * The round button that stays on top of the car's screen. Tap it to open the app, drag it to move it.
 * It needs the "Display over other apps" permission and lives as long as the service does.
 */
final class FloatingButton {
    private static final int SIZE_DP = 64;

    private final Context context;
    private final AppSettings settings;
    private final WindowManager windows;
    private View view;
    private WindowManager.LayoutParams params;

    FloatingButton(Context context) {
        this.context = context;
        this.settings = new AppSettings(context);
        this.windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    static boolean permitted(Context context) {
        return Settings.canDrawOverlays(context);
    }

    /** Shows, redraws or removes the button to match the settings. Call on the main thread. */
    void refresh() {
        hide();
        if (!settings.buttonEnabled() || !permitted(context)) return;
        final int size = Ui.dp(context, SIZE_DP);
        view = new Face(context);
        view.setAlpha((100 - settings.buttonTransparency()) / 100f);
        view.setContentDescription("Open ZeekCommand");

        params = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        DisplayMetrics screen = context.getResources().getDisplayMetrics();
        int x = settings.buttonX();
        int y = settings.buttonY();
        params.x = clamp(x < 0 ? screen.widthPixels - size - Ui.dp(context, 8) : x, screen.widthPixels - size);
        params.y = clamp(y < 0 ? (screen.heightPixels - size) / 2 : y, screen.heightPixels - size);

        view.setOnTouchListener(new Drag(size));
        try {
            windows.addView(view, params);
        } catch (RuntimeException e) {
            AppGraph.log(context).log("Could not show the floating button: " + e.getMessage());
            view = null;
        }
    }

    /** Adds the button if it should be there and is not, for example right after permission was given. */
    void showIfMissing() {
        if (view == null) refresh();
    }

    void hide() {
        if (view == null) return;
        try {
            windows.removeView(view);
        } catch (RuntimeException ignored) {
            // Already gone.
        }
        view = null;
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(value, Math.max(0, max)));
    }

    private void open() {
        Intent intent = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (ParkGate.allowed(context)) {
            // The same intent the launcher uses, so an open screen comes back the way it was left.
            intent.setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        } else {
            // Out of P an editing screen would only be covered up, so go straight to the tiles.
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        try {
            context.startActivity(intent);
        } catch (RuntimeException e) {
            AppGraph.log(context).log("Could not open the app from the button: " + e.getMessage());
        }
    }

    /** Tells a tap from a drag, moves the button with the finger and remembers where it was left. */
    private final class Drag implements View.OnTouchListener {
        private final int size;
        private final int slop;
        private float downX;
        private float downY;
        private int startX;
        private int startY;
        private boolean moved;

        Drag(int size) {
            this.size = size;
            this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    startX = params.x;
                    startY = params.y;
                    moved = false;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = event.getRawX() - downX;
                    float dy = event.getRawY() - downY;
                    if (!moved && Math.hypot(dx, dy) < slop) return true;
                    moved = true;
                    DisplayMetrics screen = context.getResources().getDisplayMetrics();
                    params.x = clamp(startX + Math.round(dx), screen.widthPixels - size);
                    params.y = clamp(startY + Math.round(dy), screen.heightPixels - size);
                    if (view != null) windows.updateViewLayout(view, params);
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (moved) settings.setButtonPosition(params.x, params.y);
                    else open();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (moved) settings.setButtonPosition(params.x, params.y);
                    return true;
                default:
                    return false;
            }
        }
    }

    private static final class Face extends View {
        private static final Object LOGO_LOCK = new Object();
        private static Bitmap logo;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Face(Context context) {
            super(context);
            synchronized (LOGO_LOCK) {
                if (logo == null) {
                    logo = BitmapFactory.decodeResource(context.getResources(), R.drawable.ic_zc_logo);
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = Math.min(getWidth(), getHeight());
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            canvas.drawCircle(d / 2f, d / 2f, d / 2f, paint);
            if (logo == null) return;
            // Fit the logo (it is not square) inside the circle with a margin, centred.
            float margin = d * 0.14f;
            float boxSize = d - 2 * margin;
            float scale = Math.min(boxSize / logo.getWidth(), boxSize / logo.getHeight());
            float w = logo.getWidth() * scale;
            float h = logo.getHeight() * scale;
            float left = (d - w) / 2f;
            float top = (d - h) / 2f;
            canvas.drawBitmap(logo, null, new RectF(left, top, left + w, top + h), paint);
        }
    }
}
