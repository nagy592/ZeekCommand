package app.carrules;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The few line icons used by the app, drawn on a 24 x 24 grid. Five of them are the group icons
 * (DRIVING, APPS, COMFORT, COMMUNICATION, GENERAL); the rest belong to the menu and buttons.
 */
final class Icons {
    static final String WHEEL = "wheel";
    static final String APPS = "apps";
    static final String THERMO = "thermo";
    static final String CHAT = "chat";
    static final String STAR = "star";
    static final String SLIDERS = "sliders";
    static final String LIST = "list";
    static final String GEAR = "gear";
    static final String LOCK = "lock";
    static final String PLUS = "plus";
    static final String MINUS = "minus";
    static final String TRASH = "trash";
    static final String EDIT = "edit";
    static final String CHEVRON = "chevron";
    static final String PIN = "pin";
    static final String TAILGATE = "tailgate";
    static final String WINDOW = "window";
    static final String DRIVER = "driver";
    static final String VOLUME = "volume";
    static final String GLOBE = "globe";
    static final String PERSON = "person";
    static final String PROFILE = "profile";
    static final String SUB_PROFILE = "sub_profile";
    static final String CLOCK = "clock";
    static final String CLOCK_RANGE = "clock_range";
    static final String LOCK_AUTO = "lock_auto";
    static final String DOOR = "door";
    static final String CHARGE = "charge";
    static final String POWER = "power";
    static final String LETTER_P = "letter_p";
    static final String LETTER_D = "letter_d";

    private Icons() {}

    /** Draws the icon inside the square whose top-left corner is (x, y). The paint's colour is used; its style is set here. */
    static void draw(Canvas c, String name, float x, float y, float size, Paint paint) {
        Paint.Style oldStyle = paint.getStyle();
        float oldWidth = paint.getStrokeWidth();
        Paint.Cap oldCap = paint.getStrokeCap();
        Paint.Join oldJoin = paint.getStrokeJoin();

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setAntiAlias(true);

        c.save();
        c.translate(x, y);
        float scale = size / 24f;
        c.scale(scale, scale);

        if (PIN.equals(name)) {
            Path p = new Path();
            p.moveTo(12, 21);
            p.cubicTo(8, 16.5f, 5.5f, 13, 5.5f, 9.5f);
            p.arcTo(new RectF(5.5f, 3, 18.5f, 16), 180, 180);
            p.cubicTo(18.5f, 13, 16, 16.5f, 12, 21);
            p.close();
            c.drawPath(p, paint);
            c.drawCircle(12, 9.5f, 2.3f, paint);
        } else if (WHEEL.equals(name)) {
            c.drawCircle(12, 12, 9, paint);
            c.drawCircle(12, 12, 2, paint);
            c.drawLine(3.2f, 10.5f, 10f, 11.7f, paint);
            c.drawLine(20.8f, 10.5f, 14f, 11.7f, paint);
            c.drawLine(12, 14, 12, 21, paint);
        } else if (APPS.equals(name)) {
            c.drawRoundRect(new RectF(4, 4, 11, 11), 1.5f, 1.5f, paint);
            c.drawRoundRect(new RectF(13, 4, 20, 11), 1.5f, 1.5f, paint);
            c.drawRoundRect(new RectF(4, 13, 11, 20), 1.5f, 1.5f, paint);
            c.drawRoundRect(new RectF(13, 13, 20, 20), 1.5f, 1.5f, paint);
        } else if (THERMO.equals(name)) {
            Path p = new Path();
            p.moveTo(14, 14.8f);
            p.lineTo(14, 5);
            p.arcTo(new RectF(10, 3, 14, 7), 0, -180);
            p.lineTo(10, 14.8f);
            p.arcTo(new RectF(8, 14.27f, 16, 22.27f), -120, -300);
            p.close();
            c.drawPath(p, paint);
            c.drawLine(12, 9, 12, 16, paint);
        } else if (CHAT.equals(name)) {
            Path p = new Path();
            p.moveTo(4, 5);
            p.lineTo(20, 5);
            p.lineTo(20, 16);
            p.lineTo(10, 16);
            p.lineTo(6, 20);
            p.lineTo(6, 16);
            p.lineTo(4, 16);
            p.close();
            c.drawPath(p, paint);
        } else if (STAR.equals(name)) {
            Path p = new Path();
            p.moveTo(12, 3);
            p.lineTo(14.7f, 8.6f);
            p.lineTo(20.8f, 9.5f);
            p.lineTo(16.4f, 13.8f);
            p.lineTo(17.4f, 19.9f);
            p.lineTo(12, 17);
            p.lineTo(6.6f, 19.9f);
            p.lineTo(7.6f, 13.8f);
            p.lineTo(3.2f, 9.5f);
            p.lineTo(9.3f, 8.6f);
            p.close();
            c.drawPath(p, paint);
        } else if (SLIDERS.equals(name)) {
            c.drawLine(4, 7, 12, 7, paint);
            c.drawLine(18, 7, 20, 7, paint);
            c.drawLine(4, 17, 6, 17, paint);
            c.drawLine(12, 17, 20, 17, paint);
            c.drawCircle(15, 7, 2.5f, paint);
            c.drawCircle(9, 17, 2.5f, paint);
        } else if (LIST.equals(name)) {
            c.drawLine(8, 6, 20, 6, paint);
            c.drawLine(8, 12, 20, 12, paint);
            c.drawLine(8, 18, 20, 18, paint);
            c.drawPoint(4, 6, paint);
            c.drawPoint(4, 12, paint);
            c.drawPoint(4, 18, paint);
        } else if (GEAR.equals(name)) {
            c.drawCircle(12, 12, 4, paint);
            c.drawLine(12, 2, 12, 5, paint);
            c.drawLine(12, 19, 12, 22, paint);
            c.drawLine(2, 12, 5, 12, paint);
            c.drawLine(19, 12, 22, 12, paint);
            c.drawLine(4.9f, 4.9f, 7, 7, paint);
            c.drawLine(17, 17, 19.1f, 19.1f, paint);
            c.drawLine(4.9f, 19.1f, 7, 17, paint);
            c.drawLine(17, 7, 19.1f, 4.9f, paint);
        } else if (LOCK.equals(name)) {
            c.drawRoundRect(new RectF(5, 11, 19, 20), 2, 2, paint);
            Path p = new Path();
            p.moveTo(8, 11);
            p.lineTo(8, 8);
            p.arcTo(new RectF(8, 4, 16, 12), 180, 180);
            p.lineTo(16, 11);
            c.drawPath(p, paint);
        } else if (PLUS.equals(name)) {
            c.drawLine(12, 5, 12, 19, paint);
            c.drawLine(5, 12, 19, 12, paint);
        } else if (MINUS.equals(name)) {
            c.drawLine(5, 12, 19, 12, paint);
        } else if (TRASH.equals(name)) {
            c.drawLine(4, 7, 20, 7, paint);
            Path lid = new Path();
            lid.moveTo(10, 7);
            lid.lineTo(10, 4);
            lid.lineTo(14, 4);
            lid.lineTo(14, 7);
            c.drawPath(lid, paint);
            Path bin = new Path();
            bin.moveTo(6, 7);
            bin.lineTo(7, 20);
            bin.lineTo(17, 20);
            bin.lineTo(18, 7);
            c.drawPath(bin, paint);
        } else if (EDIT.equals(name)) {
            Path p = new Path();
            p.moveTo(4, 20);
            p.lineTo(8, 20);
            p.lineTo(19, 9);
            p.lineTo(15, 5);
            p.lineTo(4, 16);
            p.close();
            c.drawPath(p, paint);
            c.drawLine(13.5f, 6.5f, 17.5f, 10.5f, paint);
        } else if (CHEVRON.equals(name)) {
            Path p = new Path();
            p.moveTo(9, 5);
            p.lineTo(16, 12);
            p.lineTo(9, 19);
            c.drawPath(p, paint);
        } else if (TAILGATE.equals(name)) {
            Path body = new Path();
            body.moveTo(2, 16);
            body.lineTo(2, 12.5f);
            body.cubicTo(2, 9.5f, 4.5f, 7.5f, 7.5f, 7.5f);
            body.lineTo(10.5f, 4.5f);
            body.lineTo(15.5f, 4.5f);
            body.lineTo(18, 8.5f);
            body.lineTo(20.5f, 8.5f);
            body.lineTo(20.5f, 16);
            body.close();
            c.drawPath(body, paint);
            c.drawCircle(7, 18.5f, 2.2f, paint);
            c.drawCircle(17, 18.5f, 2.2f, paint);
            Path flap = new Path();
            flap.moveTo(18, 8.5f);
            flap.lineTo(21.5f, 4.5f);
            c.drawPath(flap, paint);
        } else if (WINDOW.equals(name)) {
            Path win = new Path();
            win.moveTo(4, 18);
            win.lineTo(4, 10);
            win.lineTo(9, 5);
            win.lineTo(20, 5);
            win.lineTo(20, 18);
            win.close();
            c.drawPath(win, paint);
            Path up = new Path();
            up.moveTo(9.5f, 12);
            up.lineTo(12, 9);
            up.lineTo(14.5f, 12);
            c.drawPath(up, paint);
            Path down = new Path();
            down.moveTo(9.5f, 14.5f);
            down.lineTo(12, 17);
            down.lineTo(14.5f, 14.5f);
            c.drawPath(down, paint);
        } else if (DRIVER.equals(name)) {
            c.drawCircle(8.5f, 7, 2.3f, paint);
            Path body = new Path();
            body.moveTo(4.5f, 18.5f);
            body.cubicTo(4.5f, 13.5f, 6.5f, 11, 8.5f, 11);
            body.cubicTo(10.5f, 11, 12.5f, 13.5f, 12.5f, 18.5f);
            c.drawPath(body, paint);
            c.drawCircle(16.5f, 15, 4, paint);
            c.drawLine(16.5f, 11, 16.5f, 13, paint);
            c.drawLine(16.5f, 17, 16.5f, 19, paint);
        } else if (VOLUME.equals(name)) {
            Path spk = new Path();
            spk.moveTo(3, 10);
            spk.lineTo(7, 10);
            spk.lineTo(12, 5.5f);
            spk.lineTo(12, 18.5f);
            spk.lineTo(7, 14);
            spk.lineTo(3, 14);
            spk.close();
            c.drawPath(spk, paint);
            c.drawArc(new RectF(13.5f, 8.5f, 18.5f, 15.5f), -50, 100, false, paint);
            c.drawArc(new RectF(16, 6, 22.5f, 18), -50, 100, false, paint);
        } else if (GLOBE.equals(name)) {
            c.drawCircle(12, 12, 9, paint);
            c.drawLine(3, 12, 21, 12, paint);
            c.drawOval(new RectF(7.5f, 3, 16.5f, 21), paint);
        } else if (PERSON.equals(name)) {
            c.drawCircle(12, 7, 3, paint);
            Path body = new Path();
            body.moveTo(6, 20);
            body.cubicTo(6, 13.5f, 8.5f, 10.5f, 12, 10.5f);
            body.cubicTo(15.5f, 10.5f, 18, 13.5f, 18, 20);
            c.drawPath(body, paint);
        } else if (PROFILE.equals(name)) {
            c.drawRoundRect(new RectF(3.5f, 5, 20.5f, 19), 2.5f, 2.5f, paint);
            c.drawCircle(9, 10.5f, 2.3f, paint);
            c.drawLine(6.5f, 15, 11.5f, 15, paint);
            c.drawLine(14, 9, 18, 9, paint);
            c.drawLine(14, 12.5f, 18, 12.5f, paint);
            c.drawLine(14, 16, 18, 16, paint);
        } else if (SUB_PROFILE.equals(name)) {
            c.drawRoundRect(new RectF(3.5f, 5, 20.5f, 19), 2.5f, 2.5f, paint);
            c.drawCircle(9, 12, 2.6f, paint);
            c.drawCircle(16, 9, 0.9f, paint);
            c.drawCircle(16, 12, 0.9f, paint);
            c.drawCircle(16, 15, 0.9f, paint);
        } else if (CLOCK.equals(name)) {
            c.drawCircle(12, 12, 9, paint);
            c.drawLine(12, 12, 12, 6.5f, paint);
            c.drawLine(12, 12, 16.5f, 14, paint);
        } else if (CLOCK_RANGE.equals(name)) {
            c.drawCircle(12, 12, 7.5f, paint);
            c.drawLine(12, 12, 12, 7, paint);
            c.drawLine(12, 12, 15.5f, 13.5f, paint);
            c.drawArc(new RectF(2.5f, 2.5f, 21.5f, 21.5f), -90, 110, false, paint);
        } else if (LOCK_AUTO.equals(name)) {
            c.drawRoundRect(new RectF(3, 11, 15, 20), 2, 2, paint);
            Path shackle = new Path();
            shackle.moveTo(6, 11);
            shackle.lineTo(6, 8);
            shackle.arcTo(new RectF(6, 4, 13, 11), 180, 180);
            shackle.lineTo(13, 11);
            c.drawPath(shackle, paint);
            c.drawArc(new RectF(13, 3, 21, 11), -30, 270, false, paint);
            Path arrowHead = new Path();
            arrowHead.moveTo(18.6f, 3f);
            arrowHead.lineTo(21, 3.6f);
            arrowHead.lineTo(20, 5.8f);
            arrowHead.close();
            c.drawPath(arrowHead, paint);
        } else if (DOOR.equals(name)) {
            Path door = new Path();
            door.moveTo(4.5f, 21);
            door.lineTo(4.5f, 9);
            door.arcTo(new RectF(4.5f, 4, 11.5f, 11), 180, 90);
            door.lineTo(19.5f, 7);
            door.lineTo(19.5f, 21);
            door.close();
            c.drawPath(door, paint);
            Path win = new Path();
            win.moveTo(7, 13.5f);
            win.lineTo(7, 10);
            win.arcTo(new RectF(7, 7.3f, 11, 10), 180, 90);
            win.lineTo(17, 8.3f);
            win.lineTo(17, 13.5f);
            win.close();
            c.drawPath(win, paint);
            c.drawLine(15.5f, 17, 18, 17, paint);
        } else if (CHARGE.equals(name)) {
            Path bolt = new Path();
            bolt.moveTo(13.5f, 3);
            bolt.lineTo(7, 13);
            bolt.lineTo(11.5f, 13);
            bolt.lineTo(10, 21);
            bolt.lineTo(17.5f, 10);
            bolt.lineTo(12.5f, 10);
            bolt.close();
            c.drawPath(bolt, paint);
        } else if (POWER.equals(name)) {
            c.drawArc(new RectF(4, 4, 20, 20), -60, 300, false, paint);
            c.drawLine(12, 2.5f, 12, 11, paint);
        } else if (LETTER_P.equals(name)) {
            c.drawLine(8, 4, 8, 20, paint);
            Path loop = new Path();
            loop.moveTo(8, 4);
            loop.lineTo(14, 4);
            loop.cubicTo(18, 4, 18, 11, 14, 11);
            loop.lineTo(8, 11);
            c.drawPath(loop, paint);
        } else if (LETTER_D.equals(name)) {
            c.drawLine(7, 4, 7, 20, paint);
            Path bowl = new Path();
            bowl.moveTo(7, 4);
            bowl.lineTo(12, 4);
            bowl.cubicTo(18.5f, 4, 18.5f, 20, 12, 20);
            bowl.lineTo(7, 20);
            c.drawPath(bowl, paint);
        }

        c.restore();
        paint.setStyle(oldStyle);
        paint.setStrokeWidth(oldWidth);
        paint.setStrokeCap(oldCap);
        paint.setStrokeJoin(oldJoin);
    }
}
