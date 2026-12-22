package app.carrules.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides when a location rule should fire. Leaving needs a clearly larger distance than arriving, so a
 * position that wobbles at the edge does not fire over and over.
 */
public final class PlaceTracker {
    private static final int DEFAULT_RADIUS = 150;

    private final Map<String, Boolean> inside = new HashMap<String, Boolean>();
    private final Map<String, Boolean> last = new HashMap<String, Boolean>();

    /**
     * Takes the latest position and gear and says whether this rule should fire now. Starting up inside a
     * place counts as arriving there; starting up outside fires nothing.
     */
    public boolean update(Rule rule, double lat, double lon, float accuracy, GearState gear) {
        return evaluate(rule, rule.trigger, "", lat, lon, accuracy, gear);
    }

    /**
     * For a "parked at a saved place" rule that has an ELSE: says whether the car has just parked somewhere
     * else. Being parked elsewhere when the service starts counts, so the ELSE value is applied then too.
     */
    public boolean updateElse(Rule rule, double lat, double lon, float accuracy, GearState gear) {
        return rule.trigger == TriggerType.PLACE_PARKED
                && evaluate(rule, TriggerType.PLACE_PARKED_AWAY, "|else", lat, lon, accuracy, gear);
    }

    private boolean evaluate(Rule rule, TriggerType kind, String keyTail, double lat, double lon, float accuracy,
                             GearState gear) {
        List<double[]> places = Places.parse(rule.triggerParams.get("places"));
        if (places.isEmpty()) return false;
        int radius = DEFAULT_RADIUS;
        try {
            radius = Integer.parseInt(rule.triggerParams.get("radius").trim());
        } catch (NumberFormatException | NullPointerException ignored) {
            // The usual radius.
        }
        // A rough position says nothing about a small place.
        if (accuracy > Math.max(radius, 100)) return false;

        boolean parkedKind = kind == TriggerType.PLACE_PARKED || kind == TriggerType.PLACE_PARKED_AWAY;
        if (parkedKind && gear != GearState.PARK && gear != GearState.DRIVE && gear != GearState.REVERSE
                && gear != GearState.OTHER) {
            return false;
        }

        String key = rule.id + "|" + kind + "|" + Places.encode(places) + "|" + radius + keyTail;
        double nearest = Double.MAX_VALUE;
        for (double[] place : places) {
            nearest = Math.min(nearest, Places.metres(lat, lon, place[0], place[1]));
        }
        Boolean was = inside.get(key);
        double limit = was != null && was ? Math.max(radius * 1.5, radius + 50) : radius;
        boolean in = nearest <= limit;
        inside.put(key, in);

        boolean now;
        switch (kind) {
            case PLACE_ARRIVED:
                now = in;
                break;
            case PLACE_LEFT:
                now = !in;
                break;
            case PLACE_PARKED:
                now = in && gear == GearState.PARK;
                break;
            case PLACE_PARKED_AWAY:
                now = !in && gear == GearState.PARK;
                break;
            default:
                return false;
        }
        Boolean before = last.put(key, now);
        if (before == null) {
            return now && (kind == TriggerType.PLACE_ARRIVED || kind == TriggerType.PLACE_PARKED
                    || !keyTail.isEmpty());
        }
        return now && !before;
    }

    /** Forgets everything, so that rules switched off and on again start afresh. */
    public void forget(String ruleId) {
        for (Map<String, Boolean> map : java.util.Arrays.asList(inside, last)) {
            java.util.Iterator<String> keys = map.keySet().iterator();
            while (keys.hasNext()) {
                if (keys.next().startsWith(ruleId + "|")) keys.remove();
            }
        }
    }
}
