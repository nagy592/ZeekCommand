package app.carrules.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Road speed in km/h, from the car's speed sensor (SENSOR_TYPE_CAR_SPEED 0x00100100, getSensorLatestValue;
 * it reads 0.0 when parked). A speed rule fires once when its number is crossed, then waits before it can fire
 * again, in one of two ways the user picks:
 * <ul>
 *   <li>RESET LIMIT, a speed in km/h: a "rises above 90" rule may fire again only after the speed has dropped to
 *   its reset limit, which is 70 % of the set speed or less (63 km/h unless a lower one is entered). A "falls
 *   below 50" rule only after the speed has risen to its reset limit, at least 50 % over the set speed (75 km/h
 *   unless a higher one is entered).</li>
 *   <li>ONCE PER JOURNEY: it stays quiet until the car has been locked, or the head unit has started again.</li>
 * </ul>
 * A "falls below" rule never fires just because the car is standing still when the app starts: the speed must
 * first have reached its reset limit (in once-per-journey mode, just above the set speed).
 */
public final class Speed {
    public static final int SENSOR = 0x00100100;
    /**
     * Multiplies the sensor's number to give km/h. Android's own car speed is in metres per second, so this
     * may need to be 3.6; a drive with DRIVE &amp; ROOF WATCH running shows which.
     */
    public static final float TO_KMH = 1.0f;

    public static final String RESET = "Reset limit";
    public static final String JOURNEY = "Once per journey";
    public static final String[] AGAIN = {RESET, JOURNEY};
    /** Parameter keys: the reset limit of a "rises above" rule, and of a "falls below" rule. */
    public static final String RESET_BELOW = "resetBelow";
    public static final String RESET_ABOVE = "resetAbove";
    /** A "rises above" rule resets at this share of its speed or lower. */
    public static final float DOWN_SHARE = 0.70f;
    /** A "falls below" rule resets at this share of its speed or higher. */
    public static final float UP_SHARE = 1.50f;
    /** A "falls below" rule in once-per-journey mode arms when the speed is this much over its number. */
    public static final float JOURNEY_MARGIN = 2.0f;

    private Speed() {}

    /** True for a reading that is a real road speed. */
    public static boolean valid(Float kmh) {
        return kmh != null && !kmh.isNaN() && kmh >= 0f && kmh < 300f;
    }

    /** The sensor's number turned into km/h, or null. */
    public static Float kmh(Float sensor) {
        if (sensor == null) return null;
        Float k = sensor * TO_KMH;
        return valid(k) ? k : null;
    }

    /** The reset limit a rule gets when none is entered: 70 % (rising) or 150 % (falling) of its speed, rounded. */
    public static int defaultReset(boolean above, int kmh) {
        return above ? (int) Math.floor(kmh * DOWN_SHARE) : (int) Math.ceil(kmh * UP_SHARE);
    }

    /** The highest (rising) or lowest (falling) reset limit allowed for this speed; the same as the default. */
    public static int resetBound(boolean above, int kmh) {
        return defaultReset(above, kmh);
    }

    /** True when an entered reset limit is allowed for this speed. */
    public static boolean resetAllowed(boolean above, int kmh, int reset) {
        return reset >= 0 && (above ? reset <= resetBound(true, kmh) : reset >= resetBound(false, kmh));
    }

    /** The reset limit to use: the saved one if it is allowed, otherwise the default. */
    public static float resetAt(boolean above, int kmh, String saved) {
        try {
            int r = Integer.parseInt(saved == null ? "" : saved.trim());
            if (resetAllowed(above, kmh, r)) return r;
        } catch (NumberFormatException e) {
            // Empty or not a number: use the default.
        }
        return defaultReset(above, kmh);
    }

    public static boolean isJourney(String again) {
        return again != null && JOURNEY.equalsIgnoreCase(again.trim());
    }

    /** The value carried by a speed event. */
    public static String eventValue(float kmh) {
        return String.valueOf(kmh);
    }

    public static Float reading(String eventValue) {
        if (eventValue == null) return null;
        try {
            return Float.valueOf(eventValue.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Remembers, per rule, whether it may fire. */
    public static final class Latch {
        private final Map<String, Boolean> armed = new HashMap<String, Boolean>();
        private final Map<String, Boolean> usedThisJourney = new HashMap<String, Boolean>();

        /** True when the rule should fire on this reading. */
        public synchronized boolean fire(String ruleId, boolean above, float threshold, boolean journey,
                                         float resetAt, float now) {
            String key = ruleId + (above ? ":up" : ":down");
            if (journey && Boolean.TRUE.equals(usedThisJourney.get(key))) return false;
            Boolean state = armed.get(key);
            boolean ready = state == null ? above : state;
            if (above) {
                if (ready && now > threshold) {
                    armed.put(key, false);
                    if (journey) usedThisJourney.put(key, true);
                    return true;
                }
                if (!ready && !journey && now <= resetAt) armed.put(key, true);
            } else {
                if (ready && now < threshold) {
                    armed.put(key, false);
                    if (journey) usedThisJourney.put(key, true);
                    return true;
                }
                float armAt = journey ? threshold + JOURNEY_MARGIN : resetAt;
                if (!ready && now >= armAt) armed.put(key, true);
            }
            return false;
        }

        /** The car was locked: every once-per-journey rule may fire again on the next trip. */
        public synchronized void newJourney() {
            usedThisJourney.clear();
            for (Map.Entry<String, Boolean> e : armed.entrySet()) {
                if (e.getKey().endsWith(":up")) e.setValue(true);
                else e.setValue(false);
            }
        }
    }
}
