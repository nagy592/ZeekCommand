package app.carrules;

import android.content.Context;
import android.content.SharedPreferences;

/** Small display settings: dark or light, the colour scheme, the floating button and the side menu. */
final class AppSettings {
    static final String AUTO = "auto";
    static final String LIGHT = "light";
    static final String DARK = "dark";
    static final int MENU_MIN = 2;
    static final int MENU_MAX = 60;
    static final int MENU_DEFAULT = 8;

    private static final String PREFS = "zeekcontrol_settings";
    private static final String KEY_SCHEME = "scheme";
    private static final String KEY_MENU_SECONDS = "menu_seconds";
    private static final String KEY_ACCENT = "accent";
    private static final String KEY_BUTTON = "button";
    private static final String KEY_BUTTON_TRANSPARENCY = "button_transparency";
    private static final String KEY_BUTTON_X = "button_x";
    private static final String KEY_BUTTON_Y = "button_y";

    /** "No own colour chosen": the built-in green. */
    static final int ACCENT_DEFAULT = 0;

    private final SharedPreferences prefs;

    AppSettings(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    String scheme() {
        String value = prefs.getString(KEY_SCHEME, AUTO);
        if (LIGHT.equals(value) || DARK.equals(value)) return value;
        return AUTO;
    }

    void setScheme(String value) {
        prefs.edit().putString(KEY_SCHEME, value).apply();
    }

    int accent() {
        return prefs.getInt(KEY_ACCENT, ACCENT_DEFAULT);
    }

    void setAccent(int colour) {
        prefs.edit().putInt(KEY_ACCENT, colour).apply();
    }

    boolean buttonEnabled() {
        return prefs.getBoolean(KEY_BUTTON, true);
    }

    void setButtonEnabled(boolean value) {
        prefs.edit().putBoolean(KEY_BUTTON, value).apply();
    }

    /** 0 is solid, 80 is nearly see-through. */
    int buttonTransparency() {
        return Math.max(0, Math.min(80, prefs.getInt(KEY_BUTTON_TRANSPARENCY, 20)));
    }

    void setButtonTransparency(int percent) {
        prefs.edit().putInt(KEY_BUTTON_TRANSPARENCY, percent).apply();
    }

    /** Where the floating button was left, or -1 if it has never been moved. */
    int buttonX() {
        return prefs.getInt(KEY_BUTTON_X, -1);
    }

    int buttonY() {
        return prefs.getInt(KEY_BUTTON_Y, -1);
    }

    void setButtonPosition(int x, int y) {
        prefs.edit().putInt(KEY_BUTTON_X, x).putInt(KEY_BUTTON_Y, y).apply();
    }

    /** Whether each tile may have its own colour (picked in the rule editor). Off: all tiles use the scheme. */
    boolean tileColoursEnabled() {
        return prefs.getBoolean("tile_colours", true);
    }

    void setTileColoursEnabled(boolean value) {
        prefs.edit().putBoolean("tile_colours", value).apply();
    }

    /** A rule's own tile colour, or ACCENT_DEFAULT for the scheme's colour. */
    int tileColour(String ruleId) {
        return prefs.getInt("tile_colour_" + ruleId, ACCENT_DEFAULT);
    }

    void setTileColour(String ruleId, int colour) {
        if (colour == ACCENT_DEFAULT) {
            prefs.edit().remove("tile_colour_" + ruleId).apply();
        } else {
            prefs.edit().putInt("tile_colour_" + ruleId, colour).apply();
        }
    }

    int menuSeconds() {
        int value = prefs.getInt(KEY_MENU_SECONDS, MENU_DEFAULT);
        return Math.max(MENU_MIN, Math.min(MENU_MAX, value));
    }

    void setMenuSeconds(int value) {
        prefs.edit().putInt(KEY_MENU_SECONDS, Math.max(MENU_MIN, Math.min(MENU_MAX, value))).apply();
    }
}
