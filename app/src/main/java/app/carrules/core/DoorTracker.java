package app.carrules.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns the car's four door readings and its central lock into "opened", "closed", "locked" and "unlocked"
 * events, and answers "is this door open?" for the ONLY IF step.
 *
 * Numbers proven on the car: the door function answers 1 for an open door and 0 for a closed one, one
 * reading per zone. The central lock is one value for the whole car: 1 locked, 0 unlocked. Any other
 * number is ignored, so a door keeps the state it had until the car gives a clear answer again.
 */
public final class DoorTracker {
    /** Door states, read once for each of the four zones. */
    public static final int FUNCTION_DOOR = 0x21020100;
    /** Central lock: 1 locked, 0 unlocked. */
    public static final int FUNCTION_LOCK = 0x20100900;

    /** The doors as the rule editor offers them. Rear right is the driver's side in a right-hand-drive car. */
    public enum Door {
        DRIVER("Driver", 0x1),
        PASSENGER("Passenger", 0x4),
        REAR_RIGHT("Rear right", 0x40),
        REAR_LEFT("Rear left", 0x10),
        ALL("All", 0);

        public final String label;
        /** The car's zone number; 0 for "all", which is worked out from the four. */
        public final int zone;

        Door(String label, int zone) {
            this.label = label;
            this.zone = zone;
        }

        public static Door from(String label) {
            if (label == null) return null;
            for (Door d : values()) {
                if (d.label.equalsIgnoreCase(label.trim())) return d;
            }
            return null;
        }
    }

    private static final Door[] SINGLES = {Door.DRIVER, Door.PASSENGER, Door.REAR_RIGHT, Door.REAR_LEFT};

    private final Boolean[] open = new Boolean[SINGLES.length];
    private Boolean locked;

    /** Forgets everything, for when the car cannot be read any more. The next readings start afresh. */
    public synchronized void reset() {
        for (int i = 0; i < open.length; i++) open[i] = null;
        locked = null;
    }

    /** True for the two numbers the car uses for a clear answer. */
    public static boolean valid(Integer reading) {
        return reading != null && (reading == 0 || reading == 1);
    }

    /**
     * Takes the latest readings (null if unread) and returns what changed since the last call. The first
     * clear reading of each door, and of the lock, only sets the starting point. When no door was open and
     * one opens, or the last open door closes, an extra event for "All" is added.
     */
    public synchronized List<TriggerEvent> update(Integer driver, Integer passenger, Integer rearRight,
            Integer rearLeft, Integer lockReading) {
        List<TriggerEvent> events = new ArrayList<TriggerEvent>();
        Integer[] readings = {driver, passenger, rearRight, rearLeft};

        boolean knownBefore = true;
        boolean anyOpenBefore = false;
        for (Boolean b : open) {
            if (b == null) knownBefore = false;
            if (Boolean.TRUE.equals(b)) anyOpenBefore = true;
        }

        for (int i = 0; i < SINGLES.length; i++) {
            if (!valid(readings[i])) continue;
            Boolean now = readings[i] == 1;
            Boolean before = open[i];
            open[i] = now;
            if (before != null && !before.equals(now)) {
                events.add(TriggerEvent.door(now ? TriggerType.DOOR_OPENED : TriggerType.DOOR_CLOSED,
                        SINGLES[i].label));
            }
        }

        if (knownBefore) {
            boolean anyOpenNow = false;
            boolean allClosedNow = true;
            for (Boolean b : open) {
                if (Boolean.TRUE.equals(b)) anyOpenNow = true;
                if (!Boolean.FALSE.equals(b)) allClosedNow = false;
            }
            if (!anyOpenBefore && anyOpenNow) {
                events.add(TriggerEvent.door(TriggerType.DOOR_OPENED, Door.ALL.label));
            } else if (anyOpenBefore && allClosedNow) {
                events.add(TriggerEvent.door(TriggerType.DOOR_CLOSED, Door.ALL.label));
            }
        }

        if (valid(lockReading)) {
            Boolean now = lockReading == 1;
            Boolean before = locked;
            locked = now;
            if (before != null && !before.equals(now)) {
                events.add(TriggerEvent.of(now ? TriggerType.CAR_LOCKED : TriggerType.CAR_UNLOCKED));
            }
        }
        return events;
    }

    /**
     * Whether the door is open: TRUE or FALSE, or null if that is not known. "All" is TRUE when any door is
     * open and FALSE only when all four are known to be closed.
     */
    public synchronized Boolean isOpen(Door door) {
        if (door == null) return null;
        if (door != Door.ALL) {
            for (int i = 0; i < SINGLES.length; i++) {
                if (SINGLES[i] == door) return open[i];
            }
            return null;
        }
        boolean allClosed = true;
        for (Boolean b : open) {
            if (Boolean.TRUE.equals(b)) return Boolean.TRUE;
            if (!Boolean.FALSE.equals(b)) allClosed = false;
        }
        return allClosed ? Boolean.FALSE : null;
    }

    /** TRUE locked, FALSE unlocked, null if the car has not said yet. */
    public synchronized Boolean isLocked() {
        return locked;
    }

    /** A short phrase for the log, for example "the driver door is open". */
    public static String describe(Door door, boolean isOpen) {
        if (door == Door.ALL) return isOpen ? "a door is open" : "all doors are closed";
        return "the " + door.label.toLowerCase(Locale.ROOT) + " door is " + (isOpen ? "open" : "closed");
    }
}
