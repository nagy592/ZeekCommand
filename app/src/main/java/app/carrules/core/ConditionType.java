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
    TEMP_ABOVE("temp_above", "Only if the temperature is above", true,
            ParamDef.choice("where", "Where", Temperature.CABIN, Temperature.PLACES),
            ParamDef.integer("degrees", "Above (\u00b0C)", -20, 70, "30")),
    TEMP_BELOW("temp_below", "Only if the temperature is below", true,
            ParamDef.choice("where", "Where", Temperature.CABIN, Temperature.PLACES),
            ParamDef.integer("degrees", "Below (\u00b0C)", -20, 70, "15")),
    SENTRY_ON("sentry_on", "Only if sentry mode is on", true),
    SENTRY_OFF("sentry_off", "Only if sentry mode is off", true),
    SUNSHADE_OPEN("sunshade_open", "Only if the sunshade is open", true),
    SUNSHADE_CLOSED("sunshade_closed", "Only if the sunshade is closed", true),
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

    public static ConditionType fromId(String id) {
        for (ConditionType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
