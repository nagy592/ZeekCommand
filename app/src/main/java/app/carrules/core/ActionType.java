package app.carrules.core;

/** What a rule does. The webhook action is the bridge to Home Assistant or any other service. */
public enum ActionType {
    LOG_MESSAGE("log_message", "Write a log entry",
            ParamDef.text("message", "Message", "Text to write to the log", true)),
    NOTIFY("notify", "Show a notification",
            ParamDef.text("title", "Title", "ZeekCommand", false),
            ParamDef.text("text", "Text", "What the notification says", true)),
    LAUNCH_APP("launch_app", "Launch an app",
            ParamDef.text("package", "Package name", "com.example.app", true),
            ParamDef.text("screen", "Screen inside the app (optional)", "full name of a screen, found with SCREENS", false)),
    SET_VOLUME("set_volume", "Set media volume",
            ParamDef.integer("percent", "Volume percent", 0, 100, "30")),
    SET_DRIVE_MODE("set_drive_mode", "Set drive mode",
            ParamDef.choice("mode", "Drive mode", "Sport", "Comfort", "Standard", "Sport", DriveMode.LAST_USED)),
    PASSENGER_CLIMATE("passenger_climate", "Set climate (as saved)",
            ParamDef.climate("saved", "Saved settings")),
    TAILGATE("tailgate_height", "Set tailgate opening height",
            ParamDef.integer("percent", "Opening height (%)", 30, 100, "80")),
    WINDOWS("windows", "Open or close windows",
            ParamDef.choice("window", "Window", "Driver", "Driver", "Passenger", "Rear L", "Rear R", "All"),
            ParamDef.integer("percent", "Open (%), 0 closes; same height on all", 0, 100, "0")),
    AWAY_LOCK("away_lock", "Walk-away lock on or off",
            ParamDef.choice("state", "Walk-away lock", "Off", "On", "Off")),
    SENTRY("sentry", "Sentry mode on or off",
            ParamDef.choice("state", "Sentry mode", "On", "On", "Off")),
    CHARGE_UNLOCK("charge_auto_unlock", "Charge-port auto-unlock on or off",
            ParamDef.choice("state", "Auto-unlock when charging ends", "On", "On", "Off")),
    SET_PROFILE("set_profile", "Switch driver profile or sub profile",
            ParamDef.choice("profile", "Driver profile", Profiles.KEEP, Profiles.withKeep(Profiles.PROFILE_CHOICES)),
            ParamDef.choice("sub", "Sub profile", Profiles.KEEP, Profiles.withKeep(Profiles.SUB_CHOICES))),
    BLIND_AUTO_CLOSE("blind_auto_close", "Close sun blind with windows on or off",
            ParamDef.choice("state", "Close sun blind when closing all windows", "On", "On", "Off")),
    PASSENGER_SEAT("passenger_seat", "Passenger seat preset",
            ParamDef.choice("preset", "Passenger seat preset", "1", "1", "2", "3")),
    SUNSHADE("sunshade", "Open or close the sunshade",
            ParamDef.integer("percent", "Open (%), 0 closes", 0, 100, "0")),
    REGEN("regen", "Set energy regeneration",
            ParamDef.choice("level", "Energy regeneration", DriveSetting.STRONG, DriveSetting.STANDARD,
                    DriveSetting.STRONG)),
    ONE_PEDAL("one_pedal", "One-pedal driving on or off",
            ParamDef.choice("state", "One-pedal driving", "On", "On", "Off")),
    RULE_SWITCH("rule_switch", "Turn rules on or off",
            ParamDef.rules("rules", "Rules"),
            ParamDef.choice("state", "Set it", "Off", "On", "Off", "Toggle")),
    WEBHOOK("webhook", "Call a web address (webhook)",
            ParamDef.url("url", "Address", "http://homeassistant.local:8123/api/webhook/..."),
            ParamDef.choice("method", "Method", "POST", "POST", "GET"));

    public final String id;
    public final String label;
    private final ParamDef[] params;

    ActionType(String id, String label, ParamDef... params) {
        this.id = id;
        this.label = label;
        this.params = params;
    }

    /** True if the action talks to the car, so it needs the car's own interface. */
    public boolean needsCar() {
        return this == SET_DRIVE_MODE || this == PASSENGER_CLIMATE || this == TAILGATE
                || this == WINDOWS || this == CHARGE_UNLOCK || this == SET_PROFILE || this == SUNSHADE
                || this == REGEN || this == ONE_PEDAL || this == AWAY_LOCK || this == SENTRY || this == BLIND_AUTO_CLOSE
                || this == PASSENGER_SEAT;
    }

    public ParamDef[] params() {
        return params.clone();
    }

    public static ActionType fromId(String id) {
        for (ActionType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
