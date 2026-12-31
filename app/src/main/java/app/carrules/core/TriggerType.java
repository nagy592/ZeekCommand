package app.carrules.core;

/** Events that can start a rule. Types that need vehicle signals are hidden until a signal source exists. */
public enum TriggerType {
    SERVICE_STARTED("service_started", "Automation service started", false),
    BOOT_COMPLETED("boot_completed", "Head unit finished booting", false),
    SCREEN_ON("screen_on", "Screen turned on", false),
    POWER_CONNECTED("power_connected", "External power connected", false),
    NETWORK_CONNECTED("network_connected", "Network connected", false),
    TIME_OF_DAY("time_of_day", "At a time of day", false,
            ParamDef.time("time", "Time (24-hour HH:mm)")),
    GEAR_PARK("gear_park", "Gear changed to Park", true),
    GEAR_DRIVE("gear_drive", "Gear changed to Drive", true),
    PASSENGER_SEATED("passenger_seated", "A passenger sat down", true,
            ParamDef.choice("seat", "Seat", Seats.FRONT, Seats.ALL)),
    PASSENGER_LEFT("passenger_left", "A passenger got out", true,
            ParamDef.choice("seat", "Seat", Seats.FRONT, Seats.ALL)),
    GEAR_LEFT_PARK("gear_left_park", "Gear moved out of Park", true),
    GEAR_REVERSE("gear_reverse", "Gear changed to Reverse", true),
    CHARGING_STARTED("charging_started", "Car started charging", true),
    CHARGING_STOPPED("charging_stopped", "Car stopped charging", true),
    CHARGING_FINISHED("charging_finished", "Car finished charging", true),
    CAMPING_ON("camping_on", "Camping mode turned on", true),
    CAMPING_OFF("camping_off", "Camping mode turned off", true),
    PET_ON("pet_on", "Pet mode turned on", true),
    PET_OFF("pet_off", "Pet mode turned off", true),
    DOOR_OPENED("door_opened", "A door opened", true,
            ParamDef.choice("door", "Door", "Driver", "Driver", "Passenger", "Rear right", "Rear left", "All")),
    DOOR_CLOSED("door_closed", "A door closed", true,
            ParamDef.choice("door", "Door", "Driver", "Driver", "Passenger", "Rear right", "Rear left", "All")),
    WINDOW_OPENED("window_opened", "A window opened", true,
            ParamDef.choice("win", "Window", "Driver", "Driver", "Passenger", "Rear R", "Rear L", "All")),
    WINDOW_CLOSED("window_closed", "A window closed", true,
            ParamDef.choice("win", "Window", "Driver", "Driver", "Passenger", "Rear R", "Rear L", "All")),
    PROFILE_SWITCHED("profile_switched", "Driver profile switched", true,
            ParamDef.choice("profile", "Driver profile", Profiles.ANY, Profiles.withAny(Profiles.PROFILE_CHOICES))),
    SUBPROFILE_SELECTED("subprofile_selected", "Sub profile selected", true,
            ParamDef.choice("sub", "Sub profile", Profiles.ANY, Profiles.withAny(Profiles.SUB_CHOICES))),
    TEMP_ABOVE("temp_above", "Temperature rises above", true,
            ParamDef.choice("where", "Where", Temperature.CABIN, Temperature.PLACES),
            ParamDef.integer("degrees", "Above (\u00b0C)", -20, 70, "35")),
    TEMP_BELOW("temp_below", "Temperature falls below", true,
            ParamDef.choice("where", "Where", Temperature.CABIN, Temperature.PLACES),
            ParamDef.integer("degrees", "Below (\u00b0C)", -20, 70, "15")),
    SPEED_ABOVE("speed_above", "Speed rises above", true,
            ParamDef.integer("kmh", "Above (km/h)", 5, 200, "90"),
            ParamDef.choice("again", "Fire again", Speed.RESET, Speed.AGAIN),
            ParamDef.optionalInteger(Speed.RESET_BELOW, "Reset limit (km/h): 70% of the set speed or less",
                    "70% of the set speed", 0, 140)),
    SPEED_BELOW("speed_below", "Speed falls below", true,
            ParamDef.integer("kmh", "Below (km/h)", 5, 200, "50"),
            ParamDef.choice("again", "Fire again", Speed.RESET, Speed.AGAIN),
            ParamDef.optionalInteger(Speed.RESET_ABOVE, "Reset limit (km/h): at least 50% over the set speed",
                    "150% of the set speed", 7, 300)),
    SUNSHADE_OPENED("sunshade_opened", "Sunshade opened", true),
    SUNSHADE_CLOSED("sunshade_closed", "Sunshade closed", true),
    CAR_LOCKED("car_locked", "Car locked", true),
    CAR_UNLOCKED("car_unlocked", "Car unlocked", true),
    PLACE_ARRIVED("place_arrived", "Arrived at a saved place", false,
            ParamDef.places("places", "Places"), ParamDef.integer("radius", "Radius (metres)", 30, 1000, "150")),
    PLACE_LEFT("place_left", "Left the saved places", false,
            ParamDef.places("places", "Places"), ParamDef.integer("radius", "Radius (metres)", 30, 1000, "150")),
    PLACE_PARKED("place_parked", "Parked at a saved place", true,
            ParamDef.places("places", "Places"), ParamDef.integer("radius", "Radius (metres)", 30, 1000, "150")),
    PLACE_PARKED_AWAY("place_parked_away", "Parked somewhere else", true,
            ParamDef.places("places", "Places"), ParamDef.integer("radius", "Radius (metres)", 30, 1000, "150"));

    public final String id;
    public final String label;
    public final boolean needsVehicleSignals;
    private final ParamDef[] params;

    TriggerType(String id, String label, boolean needsVehicleSignals, ParamDef... params) {
        this.id = id;
        this.label = label;
        this.needsVehicleSignals = needsVehicleSignals;
        this.params = params;
    }

    public ParamDef[] params() {
        return params.clone();
    }

    public static TriggerType fromId(String id) {
        for (TriggerType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
