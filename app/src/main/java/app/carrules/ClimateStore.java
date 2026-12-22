package app.carrules;

import android.content.Context;
import app.carrules.core.PassengerClimate;
import java.util.Map;

/** Passenger settings saved by 0.7.0 to 0.7.2. Newer versions keep them in the rule. */
final class ClimateStore {
    private static final String PREFS = "zeekcontrol_climate";
    private static final String KEY = "passenger";

    private ClimateStore() {}

    static Map<PassengerClimate.Item, Number> load(Context context) {
        return PassengerClimate.decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, ""));
    }
}
