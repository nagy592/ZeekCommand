package app.carrules.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Opens or closes the power windows. Only in P, and only after the car has reported every window it was
 * asked to move; the position is read back afterwards, so a window that did not move is reported as
 * failed rather than assumed done.
 *
 * Read on the car (BCM_FUNC_WINDOW_POS): the position in percent open, 0 closed and 100 fully open, one
 * reading per zone. Each window answered on the zone below; two of them also answered on a second zone,
 * which is ignored. Zones that do not exist read 1016.
 *
 * The rear windows travel less than the front ones: measured on the car, the rear at 100% (its end stop) is level
 * with the front at 67%. The percent in a rule is the height in front-window terms, so all windows end up level;
 * the rear windows are sent the larger number that gives the same height (100% at most).
 */
public final class Windows {
    public static final int FUNCTION_POSITION = 0x21030300;
    /** A rear window at 100% is as low as a front window at this many percent. Measured: rear 100% is level with front 67%. */
    public static final double REAR_TRAVEL = 0.67;

    /** The windows as the rule editor offers them. */
    public enum Window {
        DRIVER("Driver", 0x10),
        PASSENGER("Passenger", 0x20),
        REAR_LEFT("Rear L", 0x100),
        REAR_RIGHT("Rear R", 0x200),
        ALL("All", 0);

        public final String label;
        /** The car's zone number; 0 for all four. */
        public final int zone;

        Window(String label, int zone) {
            this.label = label;
            this.zone = zone;
        }

        public static Window from(String label) {
            if (label == null) return null;
            for (Window w : values()) {
                if (w.label.equalsIgnoreCase(label.trim())) return w;
            }
            return null;
        }

        public boolean rear() {
            return this == REAR_LEFT || this == REAR_RIGHT;
        }

        /** The number to send this window so it ends as low as a front window at {@code percent}. */
        public int send(int percent) {
            return rear() ? (int) Math.min(100, Math.round(percent / REAR_TRAVEL)) : percent;
        }

        /** The same position as a front window would show: the opposite of {@link #send}. */
        public int height(int reading) {
            return rear() ? (int) Math.round(reading * REAR_TRAVEL) : reading;
        }

        /** The windows this choice stands for. */
        public Window[] targets() {
            return this == ALL ? new Window[] {DRIVER, PASSENGER, REAR_LEFT, REAR_RIGHT} : new Window[] {this};
        }
    }

    public interface Car {
        /** Percent open, or null if the car did not report one. */
        Integer read(int zone) throws Exception;

        void write(int zone, int percentOpen) throws Exception;
    }

    /** How close counts as "there": the windows stop a little short of some numbers. */
    private static final int TOLERANCE = 3;
    /** How many times the position is read back, each after a pause, while the glass is still moving. */
    private static final int CHECKS = 8;

    private Windows() {}

    public static boolean valid(Integer percent) {
        return percent != null && percent >= 0 && percent <= 100;
    }

    public static String set(Car car, String which, int percentOpen, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        Window window = Window.from(which);
        if (window == null) throw new IllegalStateException("Not sent: no window chosen.");
        if (percentOpen < 0 || percentOpen > 100) throw new IllegalStateException("Not sent: the opening must be 0 to 100%.");
        if (gear != GearState.PARK) throw new IllegalStateException("Not sent: windows are only moved in P.");

        Window[] targets = window.targets();
        int[] before = new int[targets.length];
        for (int i = 0; i < targets.length; i++) {
            Integer now = car.read(targets[i].zone);
            if (!valid(now)) {
                throw new IllegalStateException("Not sent: the car does not report the " + name(targets[i]) + ".");
            }
            before[i] = now;
        }

        int[] goal = new int[targets.length];
        List<Integer> moving = new ArrayList<Integer>();
        for (int i = 0; i < targets.length; i++) {
            goal[i] = targets[i].send(percentOpen);
            if (Math.abs(before[i] - goal[i]) > TOLERANCE) moving.add(i);
        }
        if (moving.isEmpty()) return describe(window, percentOpen, "already ");

        for (int i : moving) car.write(targets[i].zone, goal[i]);

        int[] after = before.clone();
        boolean done = false;
        for (int check = 0; check < CHECKS && !done; check++) {
            pause.forTheCarToAct();
            done = true;
            for (int i : moving) {
                Integer now = car.read(targets[i].zone);
                if (valid(now)) after[i] = now;
                if (Math.abs(after[i] - goal[i]) > TOLERANCE) done = false;
            }
        }
        if (!done) {
            StringBuilder stuck = new StringBuilder();
            for (int i : moving) {
                if (Math.abs(after[i] - goal[i]) <= TOLERANCE) continue;
                if (stuck.length() > 0) stuck.append(", ");
                stuck.append(name(targets[i])).append(" ").append(targets[i].height(after[i]))
                        .append("% (was ").append(targets[i].height(before[i])).append("%)");
            }
            throw new IllegalStateException("Window DID NOT REACH " + percentOpen + "%: " + stuck);
        }
        StringBuilder text = new StringBuilder();
        for (int i : moving) {
            if (text.length() > 0) text.append("; ");
            text.append(name(targets[i])).append(" now ").append(targets[i].height(after[i]))
                    .append("% (was ").append(targets[i].height(before[i])).append("%)");
        }
        return text.toString();
    }

    private static String describe(Window window, int percent, String prefix) {
        return prefix + (window == Window.ALL ? "all windows" : name(window)) + " at " + percent + "% open";
    }

    private static String name(Window w) {
        return w == Window.ALL ? "windows" : w.label.toLowerCase(Locale.ROOT) + " window";
    }
}
