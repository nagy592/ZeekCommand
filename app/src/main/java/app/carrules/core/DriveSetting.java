package app.carrules.core;

/**
 * Two settings from the car's Drive setup page, read and written on a Zeekr 7X (25 Dec 2026, SETTING TEST):
 * energy regeneration (function 0x20020500: 0x20020502 Standard, 0x20020503 Strong) and one-pedal driving
 * (function 0x20180100: 1 on, 0 off). A rule changes them only in P, and reads them back afterwards.
 */
public final class DriveSetting {
    public static final int REGEN = 0x20020500;
    public static final int REGEN_STANDARD = 0x20020502;
    public static final int REGEN_STRONG = 0x20020503;
    public static final int ONE_PEDAL = 0x20180100;
    /** Walk-away lock (lock the car when walking away with the key): 1 on, 0 off (read 25 Dec 2026). */
    public static final int AWAY_LOCK = 0x2c010200;
    /**
     * The car's own "Close sun blind when closing all windows" (also on locking or a long press of the key):
     * 1 on, 2 off (read both ways 25 Dec 2026). Not 0 for off, unlike the others.
     */
    public static final int BLIND_WITH_WINDOWS = 0x20322800;

    /** Sentry mode: 1 on, 0 off (read, and written from the app with the car in P, 25 Dec 2026). */
    public static final int SENTRY_STATUS = 0x20240100;
    /** Both settings also report in this zone; a write is tried there if the plain one changed nothing. */
    public static final int WHOLE_CAR_ZONE = 0x80000000;

    public static final String STANDARD = "Standard";
    public static final String STRONG = "Strong";

    public interface Car {
        Integer read(int function) throws Exception;

        void write(int function, int value) throws Exception;

        void writeZoned(int function, int zone, int value) throws Exception;

        default Integer readZoned(int function, int zone) throws Exception {
            return null;
        }
    }

    private DriveSetting() {}

    /** The car's value for a regeneration level by name, or null. */
    public static Integer regenValue(String label) {
        if (label == null) return null;
        String t = label.trim();
        if (t.equalsIgnoreCase(STANDARD)) return REGEN_STANDARD;
        if (t.equalsIgnoreCase(STRONG)) return REGEN_STRONG;
        return null;
    }

    public static String regenName(Integer value) {
        if (value == null) return "unknown";
        if (value == REGEN_STANDARD) return STANDARD;
        if (value == REGEN_STRONG) return STRONG;
        return "0x" + Integer.toHexString(value);
    }

    public static String setRegen(Car car, String label, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        Integer want = regenValue(label);
        if (want == null) throw new IllegalStateException("The regeneration level is not set up correctly.");
        Integer before = car.read(REGEN);
        if (before == null || regenValue(regenName(before)) == null) {
            throw new IllegalStateException("Not sent: the car does not report energy regeneration.");
        }
        return set(car, REGEN, want, before, gear, pause, "energy regeneration", regenName(want),
                regenName(before));
    }

    public static String setOnePedal(Car car, String state, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        return setOnOff(car, ONE_PEDAL, state, "one-pedal driving", gear, pause);
    }

    public static String setAwayLock(Car car, String state, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        return setOnOff(car, AWAY_LOCK, state, "walk-away lock", gear, pause);
    }

    public static String setSentry(Car car, String state, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        return setOnOff(car, SENTRY_STATUS, state, "sentry mode", gear, pause);
    }

    public static String setBlindWithWindows(Car car, String state, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        Boolean on = ChargeUnlock.wanted(state);
        String what = "close sun blind with windows";
        if (on == null) throw new IllegalStateException(what + " is not set up correctly.");
        Integer before = car.read(BLIND_WITH_WINDOWS);
        if (before == null || (before != 1 && before != 2)) {
            throw new IllegalStateException("Not sent: the car does not report " + what + ".");
        }
        return set(car, BLIND_WITH_WINDOWS, on ? 1 : 2, before, gear, pause, what, on ? "on" : "off",
                before == 1 ? "on" : "off");
    }

    /** The front passenger seat's saved position (1, 2 or 3) in zone 0x4; writing one moves the seat there. */
    public static final int SEAT_PRESET = 0x2d490f00;
    public static final int PASSENGER_ZONE = 0x4;

    /** Recalls passenger seat preset 1, 2 or 3. Only in P; no seat check (the rule's own conditions decide). */
    public static String setPassengerPreset(Car car, String preset, GearState gear, PassengerClimate.Pause pause)
            throws Exception {
        int want;
        try {
            want = Integer.parseInt(preset == null ? "" : preset.trim());
        } catch (NumberFormatException e) {
            want = 0;
        }
        if (want < 1 || want > 3) throw new IllegalStateException("The seat preset is not set up correctly.");
        if (gear != GearState.PARK) throw new IllegalStateException("Not sent: the seat preset is only recalled in P.");
        car.writeZoned(SEAT_PRESET, PASSENGER_ZONE, want);
        pause.forTheCarToAct();
        Integer after = car.readZoned(SEAT_PRESET, PASSENGER_ZONE);
        if (after == null || after != want) {
            throw new IllegalStateException("Passenger seat preset DID NOT CHANGE (reads " + after + ")");
        }
        return "passenger seat preset " + want;
    }

    /** True on, false off, null for any other reading of a 1/0 setting. */
    public static Boolean onOff(Integer reading) {
        if (reading == null) return null;
        if (reading == 1) return Boolean.TRUE;
        if (reading == 0) return Boolean.FALSE;
        return null;
    }

    private static String setOnOff(Car car, int function, String state, String what, GearState gear,
            PassengerClimate.Pause pause) throws Exception {
        Boolean on = ChargeUnlock.wanted(state);
        if (on == null) throw new IllegalStateException(what + " is not set up correctly.");
        Integer before = car.read(function);
        if (onOff(before) == null) throw new IllegalStateException("Not sent: the car does not report " + what + ".");
        return set(car, function, on ? 1 : 0, before, gear, pause, what, on ? "on" : "off",
                before == 1 ? "on" : "off");
    }

    private static String set(Car car, int function, int want, int before, GearState gear,
            PassengerClimate.Pause pause, String what, String wantName, String beforeName) throws Exception {
        if (gear != GearState.PARK) throw new IllegalStateException("Not sent: " + what + " is only changed in P.");
        if (before == want) return what + " already " + wantName;
        car.write(function, want);
        pause.forTheCarToAct();
        Integer after = car.read(function);
        if (after == null || after != want) {
            car.writeZoned(function, WHOLE_CAR_ZONE, want);
            pause.forTheCarToAct();
            after = car.read(function);
        }
        if (after == null || after != want) {
            throw new IllegalStateException(what + " DID NOT CHANGE (still " + beforeName + ")");
        }
        return what + " now " + wantName + " (was " + beforeName + ")";
    }
}
