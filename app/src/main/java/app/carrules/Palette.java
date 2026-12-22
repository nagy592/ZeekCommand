package app.carrules;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import app.carrules.core.Tint;

/**
 * Colours for the dark and light looks. AUTO follows the system setting; LIGHT and DARK override it.
 * Values match the approved design mockup.
 * A colour scheme chosen by the user replaces the green parts (accent and the tiles that are on).
 */
final class Palette {
    final boolean dark;
    final int bg;
    final int side;
    final int panel;
    final int input;
    final int line;
    final int line2;
    final int text;
    final int muted;
    int accent;
    int onAccent;
    int selected;
    final int warn;
    final int danger;
    final int tileTop;
    final int tileBottom;
    int onTop;
    int onBottom;
    final int highlight;
    final int shadow;
    final int texture;

    private Palette(boolean dark, int chosen) {
        this.dark = dark;
        if (dark) {
            bg = Color.parseColor("#0E1113");
            side = Color.parseColor("#12171A");
            panel = Color.parseColor("#171C20");
            input = Color.parseColor("#0E1113");
            line = Color.parseColor("#2A333A");
            line2 = Color.parseColor("#35414A");
            text = Color.parseColor("#EAEFF2");
            muted = Color.parseColor("#9DAAB3");
            accent = Color.parseColor("#3DD6C6");
            onAccent = Color.parseColor("#06201D");
            selected = Color.parseColor("#1E2A2C");
            warn = Color.parseColor("#F2B84B");
            danger = Color.parseColor("#FF8A7A");
            tileTop = Color.parseColor("#222A30");
            tileBottom = Color.parseColor("#181E22");
            onTop = Color.parseColor("#1B4340");
            onBottom = Color.parseColor("#143432");
            highlight = Color.argb(20, 255, 255, 255);
            shadow = Color.argb(130, 0, 0, 0);
            texture = Color.argb(7, 255, 255, 255);
        } else {
            bg = Color.parseColor("#F2F5F6");
            side = Color.parseColor("#E8EDEF");
            panel = Color.parseColor("#FFFFFF");
            input = Color.parseColor("#F2F5F6");
            line = Color.parseColor("#D3DBDF");
            line2 = Color.parseColor("#B6C2C8");
            text = Color.parseColor("#12181B");
            muted = Color.parseColor("#4F5D66");
            accent = Color.parseColor("#0B7A70");
            onAccent = Color.parseColor("#FFFFFF");
            selected = Color.parseColor("#E1F3F1");
            warn = Color.parseColor("#8A5A00");
            danger = Color.parseColor("#B3261E");
            tileTop = Color.parseColor("#FFFFFF");
            tileBottom = Color.parseColor("#E9EEF0");
            onTop = Color.parseColor("#E3F4F1");
            onBottom = Color.parseColor("#CBEAE6");
            highlight = Color.argb(240, 255, 255, 255);
            shadow = Color.argb(50, 20, 45, 55);
            texture = Color.argb(6, 0, 0, 0);
        }
        if (chosen != AppSettings.ACCENT_DEFAULT) apply(chosen);
    }

    private void apply(int chosen) {
        // Darkened on light screens and lightened on dark ones until it can be read against cards and tiles.
        accent = Tint.readableOn(chosen, panel, dark ? 4.5 : 4.0);
        onAccent = Tint.inkFor(accent);
        selected = Tint.mix(panel, chosen, 0.13f);
        onTop = Tint.mix(tileTop, chosen, dark ? 0.27f : 0.16f);
        onBottom = Tint.mix(tileBottom, chosen, dark ? 0.20f : 0.27f);
    }

    static Palette of(Context context) {
        String scheme = new AppSettings(context).scheme();
        boolean dark;
        if (AppSettings.DARK.equals(scheme)) {
            dark = true;
        } else if (AppSettings.LIGHT.equals(scheme)) {
            dark = false;
        } else {
            int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            dark = night == Configuration.UI_MODE_NIGHT_YES;
        }
        return new Palette(dark, new AppSettings(context).accent());
    }
}
