package app.carrules.core;

/** The drive modes the app can ask for, with the numbers a Zeekr 7X (software V2.1.2) uses for them. */
public enum DriveMode {
    COMFORT("Comfort", 0x22010101),
    STANDARD("Standard", 0x22010102),
    SPORT("Sport", 0x22010103);

    /** The rule choice meaning "whatever was in use when the car was last parked". */
    public static final String LAST_USED = "Last used";

    public final String label;
    public final int code;

    DriveMode(String label, int code) {
        this.label = label;
        this.code = code;
    }

    /** The mode with this label, or null. */
    public static DriveMode fromLabel(String label) {
        for (DriveMode m : values()) {
            if (m.label.equals(label)) return m;
        }
        return null;
    }

    /** The mode with this car number, or null. */
    public static DriveMode fromCode(int code) {
        for (DriveMode m : values()) {
            if (m.code == code) return m;
        }
        return null;
    }
}
