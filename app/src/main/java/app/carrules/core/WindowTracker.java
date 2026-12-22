package app.carrules.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the four window positions into "opened" and "closed" events, and answers "is this window open?"
 * for the ONLY IF step. Only open or closed matters, not how far: a window is closed at 2% or less (a shut
 * window reads 0) and open above that. A reading that is not a percentage is ignored, so a window keeps
 * the state it had until the car gives a clear answer again.
 */
public final class WindowTracker {
    /** A window at or below this many percent open counts as closed. */
    public static final int CLOSED_UP_TO = 2;

    private static final Windows.Window[] SINGLES = {Windows.Window.DRIVER, Windows.Window.PASSENGER,
            Windows.Window.REAR_LEFT, Windows.Window.REAR_RIGHT};

    private final Boolean[] open = new Boolean[SINGLES.length];

    /** The windows, in the order of {@link #update}'s arguments. */
    public static Windows.Window[] windows() {
        return SINGLES.clone();
    }

    /**
     * Takes the latest position of each window (null if unread) and returns what changed since the last
     * call. The first clear reading of each window only sets the starting point. An extra event for "All"
     * is added when the first window opens (none was open) or the last open window closes.
     */
    public synchronized List<TriggerEvent> update(Integer driver, Integer passenger, Integer rearLeft,
            Integer rearRight) {
        List<TriggerEvent> events = new ArrayList<TriggerEvent>();
        Integer[] readings = {driver, passenger, rearLeft, rearRight};

        boolean knownBefore = true;
        boolean anyOpenBefore = false;
        for (Boolean b : open) {
            if (b == null) knownBefore = false;
            if (Boolean.TRUE.equals(b)) anyOpenBefore = true;
        }

        for (int i = 0; i < SINGLES.length; i++) {
            if (!Windows.valid(readings[i])) continue;
            Boolean now = readings[i] > CLOSED_UP_TO;
            Boolean before = open[i];
            open[i] = now;
            if (before != null && !before.equals(now)) {
                events.add(TriggerEvent.window(now ? TriggerType.WINDOW_OPENED : TriggerType.WINDOW_CLOSED,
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
                events.add(TriggerEvent.window(TriggerType.WINDOW_OPENED, Windows.Window.ALL.label));
            } else if (anyOpenBefore && allClosedNow) {
                events.add(TriggerEvent.window(TriggerType.WINDOW_CLOSED, Windows.Window.ALL.label));
            }
        }
        return events;
    }

    /** Forgets everything, for when the car cannot be read any more. */
    public synchronized void reset() {
        for (int i = 0; i < open.length; i++) open[i] = null;
    }

    /**
     * Whether the window is open: TRUE or FALSE, or null if that is not known. "All" is TRUE when any window
     * is open and FALSE only when all four are known to be closed.
     */
    public synchronized Boolean isOpen(Windows.Window window) {
        if (window == null) return null;
        if (window != Windows.Window.ALL) {
            for (int i = 0; i < SINGLES.length; i++) {
                if (SINGLES[i] == window) return open[i];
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
}
