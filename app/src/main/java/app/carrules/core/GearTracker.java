package app.carrules.core;

/** Turns a stream of gear states into "changed to Park" and "changed to Drive" events. */
public final class GearTracker {
    private GearState last;
    private boolean leftPark;

    /** True if the latest update was a move out of Park. */
    public boolean leftPark() {
        return leftPark;
    }

    /**
     * Returns the trigger for this change, or null. The first gear seen only sets the starting point, and
     * a moment where the gear cannot be read is ignored.
     */
    public TriggerType update(GearState now) {
        leftPark = false;
        if (now == null || now == GearState.UNKNOWN || now == GearState.NO_CAR) return null;
        GearState before = last;
        last = now;
        if (before == null || before == now) return null;
        leftPark = before == GearState.PARK;
        if (now == GearState.PARK) return TriggerType.GEAR_PARK;
        if (now == GearState.DRIVE) return TriggerType.GEAR_DRIVE;
        if (now == GearState.REVERSE) return TriggerType.GEAR_REVERSE;
        return null;
    }
}
