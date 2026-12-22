package app.carrules.core;

/** Turns one of the car's cabin mode signals into "turned on" and "turned off". */
public final class ModeTracker {
    public static final int FUNCTION_CAMPING = 0x20314300;
    public static final int FUNCTION_PET = 0x20318E00;

    private final TriggerType on;
    private final TriggerType off;
    private Boolean last;

    public ModeTracker(TriggerType on, TriggerType off) {
        this.on = on;
        this.off = off;
    }

    /**
     * Takes the latest number (null if unread) and returns the trigger for a change, or null. The first
     * reading only sets the starting point. Nought is off; the car's "nothing there" numbers are ignored.
     */
    public TriggerType update(Integer value) {
        if (value == null || value < 0 || value == 255) return null;
        Boolean now = value != 0;
        Boolean before = last;
        last = now;
        if (before == null || before.equals(now)) return null;
        return now ? on : off;
    }
}
