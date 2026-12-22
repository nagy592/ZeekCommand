package app.carrules.core;

/**
 * Steadies a seat sensor. A new reading counts only once it has lasted: a few seconds for someone sitting
 * down, longer for leaving, so that shifting in the seat does not look like getting out and back in.
 */
public final class SeatTracker {
    public static final int EMPTY = 0x203301;
    public static final int OCCUPIED = 0x203302;

    /** The tracker for the rear seats, whose readings are 1 (empty) and 2 (occupied). */
    public static SeatTracker rear() {
        return new SeatTracker(Seats.EMPTY, Seats.OCCUPIED);
    }

    private final int emptyCode;
    private final int occupiedCode;

    public SeatTracker() {
        this(EMPTY, OCCUPIED);
    }

    public SeatTracker(int emptyCode, int occupiedCode) {
        this.emptyCode = emptyCode;
        this.occupiedCode = occupiedCode;
    }

    static final long SIT_MS = 3000L;
    static final long LEAVE_MS = 10000L;

    private Boolean steady;
    private Boolean pending;
    private long since;

    /**
     * Takes the latest sensor number (null if it could not be read) and returns whether the seat is
     * occupied, or null if that is not known yet. The first good reading counts at once.
     */
    public Boolean update(Integer reading, long nowMs) {
        Boolean raw = null;
        if (reading != null && reading == occupiedCode) raw = Boolean.TRUE;
        if (reading != null && reading == emptyCode) raw = Boolean.FALSE;
        if (raw == null || raw.equals(steady)) {
            pending = null;
        } else if (steady == null) {
            steady = raw;
        } else if (!raw.equals(pending)) {
            pending = raw;
            since = nowMs;
        } else if (nowMs - since >= (raw ? SIT_MS : LEAVE_MS)) {
            steady = raw;
            pending = null;
        }
        return steady;
    }
}
