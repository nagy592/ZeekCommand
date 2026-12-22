package app.carrules.core;

/**
 * The car's setting "Auto-unlock charging port when charging ends" (More settings on the Charging page).
 * Read on the car with the plug in: 1 with the setting on, 0 with it off. Switching it from a rule is only done
 * in P, and the setting is read back afterwards.
 */
public final class ChargeUnlock {
    public static final int FUNCTION = 0x24215700;

    public interface Car {
        Integer read() throws Exception;

        void write(int value) throws Exception;
    }

    private ChargeUnlock() {}

    /** The state a rule asks for: "On" is true, "Off" is false, anything else is null. */
    public static Boolean wanted(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.equalsIgnoreCase("On")) return Boolean.TRUE;
        if (t.equalsIgnoreCase("Off")) return Boolean.FALSE;
        return null;
    }

    /** True on, false off, null for any other reading. */
    public static Boolean isOn(Integer reading) {
        if (reading == null) return null;
        if (reading == 1) return Boolean.TRUE;
        if (reading == 0) return Boolean.FALSE;
        return null;
    }

    public static String set(Car car, boolean on, GearState gear, PassengerClimate.Pause pause) throws Exception {
        if (gear != GearState.PARK) {
            throw new IllegalStateException("Not sent: the charge-port setting is only changed in P.");
        }
        Boolean before = isOn(car.read());
        if (before == null) {
            throw new IllegalStateException("Not sent: the car does not report this setting.");
        }
        String name = on ? "on" : "off";
        if (before == on) return "charge-port auto-unlock already " + name;
        car.write(on ? 1 : 0);
        pause.forTheCarToAct();
        Boolean after = isOn(car.read());
        if (after == null || after != on) {
            throw new IllegalStateException("Charge-port auto-unlock DID NOT CHANGE (still "
                    + (after == null ? "unknown" : after ? "on" : "off") + ")");
        }
        return "charge-port auto-unlock now " + name + " (was " + (before ? "on" : "off") + ")";
    }
}
