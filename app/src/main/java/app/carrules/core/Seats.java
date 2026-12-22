package app.carrules.core;

import java.util.Locale;

/** The seats a rule can ask about: the front passenger and the three rear seats. */
public final class Seats {
    public static final String FRONT = "Front";
    public static final String REAR_LEFT = "Rear left";
    public static final String REAR_MIDDLE = "Rear middle";
    public static final String REAR_RIGHT = "Rear right";
    public static final String[] ALL = {FRONT, REAR_LEFT, REAR_MIDDLE, REAR_RIGHT};

    /**
     * The car's occupant detection by seat position (SETTING_FUNC_SEAT_ROW_ODS_STS). Read with a zone: 1 is
     * empty and 2 is occupied. Left and right are as seen from the seat, in a right-hand-drive car.
     */
    public static final int FUNCTION_ROW_ODS = 0x2D492100;
    public static final int EMPTY = 1;
    public static final int OCCUPIED = 2;
    private static final int ZONE_REAR_LEFT = 0x10;
    private static final int ZONE_REAR_MIDDLE = 0x80;
    private static final int ZONE_REAR_RIGHT = 0x40;

    private Seats() {}

    /** A rule saved before seats existed has no seat; that means the front passenger. */
    public static String normalise(String seat) {
        if (seat == null) return FRONT;
        String s = seat.trim();
        for (String known : ALL) {
            if (known.equalsIgnoreCase(s)) return known;
        }
        return s.isEmpty() ? FRONT : s;
    }

    public static boolean isRear(String seat) {
        return zone(seat) != 0;
    }

    /** The zone to read for a rear seat, or 0 for the front seat and unknown names. */
    public static int zone(String seat) {
        String s = normalise(seat);
        if (REAR_LEFT.equals(s)) return ZONE_REAR_LEFT;
        if (REAR_MIDDLE.equals(s)) return ZONE_REAR_MIDDLE;
        if (REAR_RIGHT.equals(s)) return ZONE_REAR_RIGHT;
        return 0;
    }

    /** For example "REAR LEFT PASSENGER IN". */
    public static String line(String seat, boolean in, boolean trigger) {
        String s = normalise(seat).toUpperCase(Locale.ROOT);
        String who = FRONT.equalsIgnoreCase(s) ? "FRONT PASSENGER" : s + " PASSENGER";
        if (trigger) return who + (in ? " GETS IN" : " GETS OUT");
        return who + (in ? " IS IN" : " IS OUT");
    }
}
