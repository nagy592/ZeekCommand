package app.carrules.core;

/** Optional checks that must pass before a triggered rule runs its action. */
public enum ConditionType {
    ALWAYS("always", "No condition", false),
    TIME_WINDOW("time_window", "Only between two times", false,
            ParamDef.time("start", "From (HH:mm)"),
            ParamDef.time("end", "Until (HH:mm)")),
    ONLY_IF_PARKED("only_if_parked", "Only if the car is parked", true),
    COOLDOWN("cooldown", "At most once every N minutes", false,
            ParamDef.integer("minutes", "Minutes", 1, 1440, "10")),
    DOOR_IS_OPEN("door_is_open", "Only if a door is open", true,
            ParamDef.choice("door", "Door", "Driver", "Driver", "Passenger", "Rear right", "Rear left", "All")),
    DOOR_IS_CLOSED("door_is_closed", "Only if a door is closed", true,
            ParamDef.choice("door", "Door", "Driver", "Driver", "Passenger", "Rear right", "Rear left", "All")),
    WINDOW_IS_OPEN("window_is_open", "Only if a window is open", true,
            ParamDef.choice("win", "Window", "Driver", "Driver", "Passenger", "Rear R", "Rear L", "All")),
    WINDOW_IS_CLOSED("window_is_closed", "Only if a window is closed", true,
            ParamDef.choice("win", "Window", "Driver", "Driver", "Passenger", "Rear R", "Rear L", "All")),
    CAR_IS_LOCKED("car_is_locked", "Only if the car is locked", true),
    CAR_IS_UNLOCKED("car_is_unlocked", "Only if the car is unlocked", true),
    PASSENGER_IN("passenger_in", "Only if a passenger is in", true,
            ParamDef.choice("seat", "Seat", Seats.FRONT, Seats.ALL)),
    PASSENGER_OUT("passenger_out", "Only if a passenger is out", true,
            ParamDef.choice("seat", "Seat", Seats.FRONT, Seats.ALL)),
    PROFILE_IS("profile_is", "Only if this driver profile is on", true,
            ParamDef.choice("profile", "Driver profile", "1", Profiles.PROFILE_CHOICES)),
    SUBPROFILE_IS("subprofile_is", "Only if this sub profile is on", true,
            ParamDef.choice("sub", "Sub profile", "1", Profiles.SUB_CHOICES)),
    CHARGE_UNLOCK_ON("charge_unlock_on", "Only if charge-port auto-unlock is on", true),
    CHARGE_UNLOCK_OFF("charge_unlock_off", "Only if charge-port auto-unlock is off", true),
    TEMPERATURE("temperature", "Only if the temperature is above or below", true,
            ParamDef.choice("where", "Where", Temperature.CABIN, Temperature.PLACES),
            ParamDef.choice("is", "Is", "Above", "Above", "Below"),
            ParamDef.integer("degrees", "Degrees (\u00b0C)", -20, 70, "30")),
    SPEED("speed", "Only if the speed is above or below", true,
            ParamDef.choice("is", "Is", "Above", "Above", "Below"),
            ParamDef.integer("kmh", "Speed (km/h)", 0, 200, "50")),
    SENTRY("sentry", "Only if sentry mode is on or off", true,
            ParamDef.choice("state", "Sentry mode is", "On", "On", "Off")),
    SUNSHADE("sunshade", "Only if the sunshade is open or closed", true,
            ParamDef.choice("state", "Sunshade is", "Closed", "Open", "Closed")),
    RULE_STATE("rule_state", "Only if another rule is on or off", false,
            ParamDef.rule("rule", "Rule"),
            ParamDef.choice("state", "That rule is", "On", "On", "Off"));

    public final String id;
    public final String label;
    public final boolean needsVehicleSignals;
    private final ParamDef[] params;

    ConditionType(String id, String label, boolean needsVehicleSignals, ParamDef... params) {
        this.id = id;
        this.label = label;
        this.needsVehicleSignals = needsVehicleSignals;
        this.params = params;
    }

    public ParamDef[] params() {
        return params.clone();
    }

    /**
     * For a stored rule: the condition for an id, also turning the separate on/off conditions of 0.10.32 to
     * 0.10.40 (sunshade open/closed, sentry on/off, temperature above/below) into today's single ones, with
     * the choice they stood for put into params.
     */
    public static ConditionType fromStored(String id, java.util.Map<String, String> params) {
        if (id == null) return null;
        switch (id) {
            case "sunshade_open":
            case "sunshade_closed":
                params.put("state", id.equals("sunshade_open") ? "Open" : "Closed");
                return SUNSHADE;
            case "sentry_on":
            case "sentry_off":
                params.put("state", id.equals("sentry_on") ? "On" : "Off");
                return SENTRY;
            case "temp_above":
            case "temp_below":
                params.put("is", id.equals("temp_above") ? "Above" : "Below");
                return TEMPERATURE;
            default:
                return fromId(id);
        }
    }

    public static ConditionType fromId(String id) {
        for (ConditionType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
