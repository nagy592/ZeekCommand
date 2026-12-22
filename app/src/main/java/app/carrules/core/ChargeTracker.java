package app.carrules.core;

/** Turns the car's charge plug state into "started charging" and "stopped charging". */
public final class ChargeTracker {
    public static final int FUNCTION_PLUG_STATE = 0x24130200;

    private static final int PREPARED = 0x24130201;
    private static final int CHARGING = 0x24130202;
    private static final int COMPLETED = 0x24130203;
    private static final int ERROR = 0x24130205;
    private static final int HEATING = 0x24130208;
    private static final int CONNECTED = 0x24130209;
    private static final int DISCONNECTED = 0x2413020A;
    private static final int PAUSED = 0x2413020B;

    private Boolean last;
    private Integer lastState;
    private boolean finished;

    /** True if the latest update was the car reaching "charging completed". */
    public boolean finished() {
        return finished;
    }

    /**
     * Takes the latest number (null if unread) and returns the trigger for a change, or null. The first
     * reading only sets the starting point. A pause or battery warming keeps what was there before.
     */
    public TriggerType update(Integer state) {
        finished = false;
        if (state != null) {
            finished = lastState != null && state == COMPLETED && lastState != COMPLETED;
            lastState = state;
        }
        Boolean now = charging(state);
        if (now == null) return null;
        Boolean before = last;
        last = now;
        if (before == null || before.equals(now)) return null;
        return now ? TriggerType.CHARGING_STARTED : TriggerType.CHARGING_STOPPED;
    }

    private static Boolean charging(Integer state) {
        if (state == null) return null;
        int v = state;
        if (v == CHARGING) return Boolean.TRUE;
        if (v == PREPARED || v == COMPLETED || v == ERROR || v == CONNECTED || v == DISCONNECTED) {
            return Boolean.FALSE;
        }
        return null;
    }
}
