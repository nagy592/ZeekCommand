package app.carrules.core;

/**
 * Works out which drive mode to remember as "last used": the one the car was in when it was last put into
 * Park. Nothing is remembered while parked, so a car that starts up in its own default mode does not
 * overwrite the memory, and neither does the drive that follows until it ends.
 */
public final class DriveMemory {
    private DriveMode during;

    /** Takes the latest readings and returns the mode to store now, or null. */
    public DriveMode update(GearState gear, Integer code) {
        if (gear == GearState.DRIVE || gear == GearState.REVERSE || gear == GearState.OTHER) {
            DriveMode mode = code == null ? null : DriveMode.fromCode(code);
            if (mode != null) during = mode;
            return null;
        }
        if (gear != GearState.PARK) return null;
        DriveMode keep = during;
        during = null;
        return keep;
    }
}
