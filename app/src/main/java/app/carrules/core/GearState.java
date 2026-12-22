package app.carrules.core;

/** The gear as the car reports it, reduced to what the app needs. */
public enum GearState {
    /** No car interface on this device (for example a phone used for trying the app). */
    NO_CAR,
    /** There is a car, but the gear could not be read just now. */
    UNKNOWN,
    PARK,
    DRIVE,
    REVERSE,
    /** A real gear that is none of P, D and R, such as neutral. */
    OTHER;

    private static final int PARK_VALUE = 0x00200230;
    private static final int DRIVE_VALUE = 0x00200220;
    /** The maker's number for reverse; not yet seen on the car itself. */
    private static final int REVERSE_VALUE = 0x00200240;
    private static final int GEAR_FAMILY = 0x00200200;

    /** Turns the number from the car's gear sensor into a state. P and D were confirmed on a Zeekr 7X. */
    public static GearState fromSensor(int value) {
        if (value == PARK_VALUE) return PARK;
        if (value == DRIVE_VALUE) return DRIVE;
        if (value == REVERSE_VALUE) return REVERSE;
        if ((value & 0xFFFFFF00) == GEAR_FAMILY && value != GEAR_FAMILY) return OTHER;
        return UNKNOWN;
    }

    /** Rules and settings may only be changed in P. When the gear cannot be read, editing stays locked. */
    public boolean editingAllowed() {
        return this == PARK || this == NO_CAR;
    }

    /** TRUE in P, FALSE in another gear, null when not known. */
    public Boolean parked() {
        if (this == PARK) return Boolean.TRUE;
        if (this == DRIVE || this == REVERSE || this == OTHER) return Boolean.FALSE;
        return null;
    }
}
