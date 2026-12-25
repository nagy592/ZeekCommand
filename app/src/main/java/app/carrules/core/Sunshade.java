package app.carrules.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The electric sunshade under the glass roof. Read on a Zeekr 7X (25 Dec 2026): function 0x20080100 in zone 0x8
 * gives the position, 1 fully closed and 26 fully open, the same whichever button moves it. Writing a position
 * there with the car in P moved the shade both ways (SETTING TEST, 25 Dec 2026). A rule gives a percentage,
 * which is turned into that 1 to 26 scale.
 */
public final class Sunshade {
    public static final int FUNCTION = 0x20080100;
    public static final int ZONE = 0x8;
    public static final int CLOSED = 1;
    public static final int OPEN = 26;
    /** At or below this position the shade counts as closed, so a reading of 2 while it settles is still closed. */
    public static final int CLOSED_UP_TO = 2;
    /** How close the shade must get to the asked position. */
    private static final int NEAR = 1;
    /** The shade takes about 15 s end to end; checks are 1.5 s apart. */
    private static final int CHECKS = 16;

    public interface Car {
        Integer read() throws Exception;

        void write(int position) throws Exception;
    }

    private Sunshade() {}

    /** True for a reading that is a position. */
    public static boolean valid(Integer reading) {
        return reading != null && reading >= 0 && reading <= OPEN + 4;
    }

    /** A percentage (0 closed, 100 fully open) as the car's position number. */
    public static int position(int percent) {
        int p = Math.max(0, Math.min(100, percent));
        return CLOSED + Math.round(p * (OPEN - CLOSED) / 100f);
    }

    /** The car's position number as a percentage. */
    public static int percent(int position) {
        int p = Math.max(CLOSED, Math.min(OPEN, position));
        return Math.round((p - CLOSED) * 100f / (OPEN - CLOSED));
    }

    /** True open, false closed, null for anything that is not a position. */
    public static Boolean isOpen(Integer reading) {
        if (!valid(reading)) return null;
        return reading > CLOSED_UP_TO;
    }

    /** Moves the shade for a rule. Only in P. Waits until it gets there and throws if it does not. */
    public static String set(Car car, int percent, GearState gear, PassengerClimate.Pause pause) throws Exception {
        if (gear != GearState.PARK) {
            throw new IllegalStateException("Not sent: the sunshade is only moved in P.");
        }
        Integer before = car.read();
        if (!valid(before)) throw new IllegalStateException("Not sent: the car does not report the sunshade.");
        int target = position(percent);
        String asked = percent <= 0 ? "closed" : percent >= 100 ? "fully open" : percent + "% open";
        if (Math.abs(before - target) <= NEAR) return "sunshade already " + asked;
        car.write(target);
        Integer now = before;
        for (int i = 0; i < CHECKS; i++) {
            pause.forTheCarToAct();
            now = car.read();
            if (valid(now) && Math.abs(now - target) <= NEAR) {
                return "sunshade now " + asked + " (was " + percent(before) + "%)";
            }
        }
        throw new IllegalStateException("Sunshade DID NOT REACH " + asked + " (reads "
                + (valid(now) ? percent(now) + "%" : "unknown") + ")");
    }

    /** Turns position readings into "opened" and "closed" events and answers "is it open?". */
    public static final class Tracker {
        private Boolean open;

        /** Takes the latest reading (null if unread). The first clear reading only sets the starting point. */
        public synchronized List<TriggerEvent> update(Integer reading) {
            List<TriggerEvent> events = new ArrayList<TriggerEvent>();
            Boolean now = Sunshade.isOpen(reading);
            if (now == null) return events;
            Boolean before = open;
            open = now;
            if (before != null && !before.equals(now)) {
                events.add(TriggerEvent.of(now ? TriggerType.SUNSHADE_OPENED : TriggerType.SUNSHADE_CLOSED));
            }
            return events;
        }

        public synchronized Boolean isOpen() {
            return open;
        }

        public synchronized void reset() {
            open = null;
        }
    }
}
