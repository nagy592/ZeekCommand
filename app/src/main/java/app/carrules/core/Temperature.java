package app.carrules.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Cabin and outside temperature, in degrees Celsius, as the car's sensors give them (getSensorLatestValue:
 * cabin 0x00100C00 read 25.4, outside 0x00100B00 read 32.0 on a Zeekr 7X). A "rises above" rule fires when
 * the temperature goes over its number (or already is when first read), and only again after it has dropped
 * a full degree below it; "falls below" works the other way round. That stops a reading that wavers around
 * the number from firing over and over.
 */
public final class Temperature {
    public static final int SENSOR_CABIN = 0x00100C00;
    public static final int SENSOR_OUTSIDE = 0x00100B00;
    public static final String CABIN = "Cabin";
    public static final String OUTSIDE = "Outside";
    public static final String[] PLACES = {CABIN, OUTSIDE};
    /** How far back across the number the temperature must go before the rule can fire again. */
    public static final float REARM = 1.0f;

    private Temperature() {}

    /** True for a reading that is a real temperature (the car gives odd numbers when it has none). */
    public static boolean valid(Float t) {
        return t != null && !t.isNaN() && t > -45f && t < 90f;
    }

    /** The value carried by a temperature event: where, a colon, and the reading. */
    public static String eventValue(String where, float reading) {
        return where + ":" + reading;
    }

    public static String where(String eventValue) {
        if (eventValue == null) return null;
        int colon = eventValue.indexOf(':');
        return colon < 0 ? null : eventValue.substring(0, colon);
    }

    public static Float reading(String eventValue) {
        if (eventValue == null) return null;
        int colon = eventValue.indexOf(':');
        if (colon < 0) return null;
        try {
            return Float.valueOf(eventValue.substring(colon + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Remembers, per rule, whether it may fire again. */
    public static final class Latch {
        private final Map<String, Boolean> armed = new HashMap<String, Boolean>();

        /** True when the rule should fire on this reading. */
        public synchronized boolean fire(String ruleId, boolean above, float threshold, float now) {
            boolean ready = !Boolean.FALSE.equals(armed.get(ruleId));
            if (above) {
                if (ready && now > threshold) {
                    armed.put(ruleId, false);
                    return true;
                }
                if (!ready && now <= threshold - REARM) armed.put(ruleId, true);
            } else {
                if (ready && now < threshold) {
                    armed.put(ruleId, false);
                    return true;
                }
                if (!ready && now >= threshold + REARM) armed.put(ruleId, true);
            }
            return false;
        }
    }
}
