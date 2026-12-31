package app.carrules;

import android.content.Context;
import android.content.pm.PackageManager;
import app.carrules.core.ActionType;
import app.carrules.core.ChargeUnlock;
import app.carrules.core.ConditionType;
import app.carrules.core.Seats;
import app.carrules.core.Speed;
import app.carrules.core.PassengerClimate;
import app.carrules.core.Profiles;
import app.carrules.core.Rule;
import app.carrules.core.TriggerType;
import java.util.Locale;
import java.util.Map;

/**
 * Short keywords and group icons for tiles and pickers. The wording lives only here, so it is
 * easy to change once it has been discussed.
 */
final class Words {
    private Words() {}

    // ----- group icons -----

    static String triggerIcon(TriggerType t) {
        switch (t) {
            case GEAR_PARK:
                return Icons.LETTER_P;
            case GEAR_DRIVE:
                return Icons.LETTER_D;
            case PASSENGER_SEATED:
            case PASSENGER_LEFT:
                return Icons.PERSON;
            case PROFILE_SWITCHED:
                return Icons.DRIVER;
            case SUBPROFILE_SELECTED:
                return Icons.SUB_PROFILE;
            case CHARGING_STARTED:
            case CHARGING_STOPPED:
            case CHARGING_FINISHED:
                return Icons.CHARGE;
            case SERVICE_STARTED:
            case BOOT_COMPLETED:
                return Icons.POWER;
            case POWER_CONNECTED:
            case GEAR_LEFT_PARK:
            case GEAR_REVERSE:
                return Icons.WHEEL;
            case PLACE_ARRIVED:
            case PLACE_LEFT:
            case PLACE_PARKED:
            case PLACE_PARKED_AWAY:
                return Icons.PIN;
            case DOOR_OPENED:
            case DOOR_CLOSED:
                return Icons.DOOR;
            case WINDOW_OPENED:
            case WINDOW_CLOSED:
            case SUNSHADE_OPENED:
            case SUNSHADE_CLOSED:
                return Icons.WINDOW;
            case TEMP_ABOVE:
            case TEMP_BELOW:
                return Icons.THERMO;
            case SPEED_ABOVE:
            case SPEED_BELOW:
                return Icons.WHEEL;
            case CAR_LOCKED:
            case CAR_UNLOCKED:
                return Icons.LOCK;
            case NETWORK_CONNECTED:
                return Icons.GLOBE;
            case TIME_OF_DAY:
                return Icons.CLOCK;
            default:
                return Icons.STAR;
        }
    }

    static String conditionIcon(ConditionType c) {
        switch (c) {
            case ONLY_IF_PARKED:
                return Icons.LETTER_P;
            case TIME_WINDOW:
                return Icons.CLOCK_RANGE;
            case DOOR_IS_OPEN:
            case DOOR_IS_CLOSED:
                return Icons.DOOR;
            case WINDOW_IS_OPEN:
            case WINDOW_IS_CLOSED:
            case SUNSHADE:
                return Icons.WINDOW;
            case RULE_STATE:
                return Icons.LIST;
            case SENTRY:
                return Icons.LOCK;
            case TEMPERATURE:
                return Icons.THERMO;
            case SPEED:
                return Icons.WHEEL;
            case CAR_IS_LOCKED:
            case CAR_IS_UNLOCKED:
                return Icons.LOCK;
            case CHARGE_UNLOCK_ON:
            case CHARGE_UNLOCK_OFF:
                return Icons.LOCK_AUTO;
            case PASSENGER_IN:
            case PASSENGER_OUT:
                return Icons.PERSON;
            case PROFILE_IS:
                return Icons.PROFILE;
            case SUBPROFILE_IS:
                return Icons.SUB_PROFILE;
            default:
                return Icons.STAR;
        }
    }

    static String actionIcon(ActionType a) {
        switch (a) {
            case SET_DRIVE_MODE:
                return Icons.WHEEL;
            case SET_PROFILE:
                return Icons.PROFILE;
            case LAUNCH_APP:
                return Icons.APPS;
            case SET_VOLUME:
                return Icons.VOLUME;
            case PASSENGER_CLIMATE:
                return Icons.THERMO;
            case TAILGATE:
                return Icons.TAILGATE;
            case WINDOWS:
            case SUNSHADE:
            case BLIND_AUTO_CLOSE:
                return Icons.WINDOW;
            case PASSENGER_SEAT:
                return Icons.PERSON;
            case REGEN:
            case ONE_PEDAL:
                return Icons.WHEEL;
            case RULE_SWITCH:
                return Icons.LIST;
            case CHARGE_UNLOCK:
                return Icons.LOCK_AUTO;
            case AWAY_LOCK:
            case SENTRY:
                return Icons.LOCK;
            case NOTIFY:
                return Icons.CHAT;
            case WEBHOOK:
                return Icons.GLOBE;
            default:
                return Icons.STAR;
        }
    }

    // ----- keywords for the pickers -----

    static String trigger(TriggerType t) {
        switch (t) {
            case SERVICE_STARTED:
                return "APP START";
            case BOOT_COMPLETED:
                return "UNIT START";
            case SCREEN_ON:
                return "SCREEN ON";
            case POWER_CONNECTED:
                return "UNIT POWER";
            case CHARGING_STARTED:
                return "CHARGING ON";
            case CHARGING_STOPPED:
                return "CHARGING OFF";
            case GEAR_LEFT_PARK:
                return "PARK OFF";
            case GEAR_REVERSE:
                return "REVERSE";
            case CHARGING_FINISHED:
                return "CHARGE DONE";
            case PLACE_ARRIVED:
                return "ARRIVE AT PLACE";
            case PLACE_LEFT:
                return "LEAVE PLACE";
            case PLACE_PARKED:
                return "PARKED AT PLACE";
            case PLACE_PARKED_AWAY:
                return "PARKED ELSEWHERE";
            case NETWORK_CONNECTED:
                return "ONLINE";
            case TIME_OF_DAY:
                return "AT TIME";
            case GEAR_PARK:
                return "PARK";
            case GEAR_DRIVE:
                return "DRIVE";
            case PASSENGER_SEATED:
                return "PASSENGER IN";
            case PASSENGER_LEFT:
                return "PASSENGER OUT";
            case PROFILE_SWITCHED:
                return "PROFILE SWITCH";
            case SUBPROFILE_SELECTED:
                return "SUB PROFILE";
            case CAMPING_ON:
                return "CAMPING ON";
            case CAMPING_OFF:
                return "CAMPING OFF";
            case PET_ON:
                return "PET MODE ON";
            case PET_OFF:
                return "PET MODE OFF";
            case DOOR_OPENED:
                return "DOOR OPENS";
            case DOOR_CLOSED:
                return "DOOR CLOSES";
            case WINDOW_OPENED:
                return "WINDOW OPENS";
            case WINDOW_CLOSED:
                return "WINDOW CLOSES";
            case TEMP_ABOVE:
                return "TEMP ABOVE";
            case TEMP_BELOW:
                return "TEMP BELOW";
            case SPEED_ABOVE:
                return "SPEED ABOVE";
            case SPEED_BELOW:
                return "SPEED BELOW";
            case SUNSHADE_OPENED:
                return "SUNSHADE OPENS";
            case SUNSHADE_CLOSED:
                return "SUNSHADE CLOSES";
            case CAR_LOCKED:
                return "CAR LOCKS";
            case CAR_UNLOCKED:
                return "CAR UNLOCKS";
            default:
                return t.label.toUpperCase(Locale.ROOT);
        }
    }

    static String condition(ConditionType c) {
        switch (c) {
            case ALWAYS:
                return "ALWAYS";
            case TIME_WINDOW:
                return "TIME WINDOW";
            case ONLY_IF_PARKED:
                return "PARKED";
            case COOLDOWN:
                return "COOLDOWN";
            case DOOR_IS_OPEN:
                return "DOOR OPEN";
            case DOOR_IS_CLOSED:
                return "DOOR CLOSED";
            case WINDOW_IS_OPEN:
                return "WINDOW OPEN";
            case WINDOW_IS_CLOSED:
                return "WINDOW CLOSED";
            case CAR_IS_LOCKED:
                return "LOCKED";
            case CAR_IS_UNLOCKED:
                return "UNLOCKED";
            case PASSENGER_IN:
                return "PASSENGER IN";
            case PASSENGER_OUT:
                return "PASSENGER OUT";
            case PROFILE_IS:
                return "PROFILE IS";
            case SUBPROFILE_IS:
                return "SUB PROFILE IS";
            case CHARGE_UNLOCK_ON:
                return "AUTO-UNLOCK ON";
            case CHARGE_UNLOCK_OFF:
                return "AUTO-UNLOCK OFF";
            case SUNSHADE:
                return "SUNSHADE";
            case RULE_STATE:
                return "RULE ON/OFF";
            case TEMPERATURE:
                return "TEMPERATURE";
            case SPEED:
                return "SPEED";
            case SENTRY:
                return "SENTRY";
            default:
                return c.label.toUpperCase(Locale.ROOT);
        }
    }

    static String action(ActionType a) {
        switch (a) {
            case LOG_MESSAGE:
                return "LOG";
            case NOTIFY:
                return "NOTIFY";
            case LAUNCH_APP:
                return "OPEN APP";
            case SET_VOLUME:
                return "VOLUME";
            case SET_DRIVE_MODE:
                return "DRIVE MODE";
            case SET_PROFILE:
                return "PROFILE";
            case PASSENGER_CLIMATE:
                return "CLIMATE";
            case WEBHOOK:
                return "WEBHOOK";
            case TAILGATE:
                return "TAILGATE";
            case WINDOWS:
                return "WINDOWS";
            case CHARGE_UNLOCK:
                return "CHARGE PORT";
            case SUNSHADE:
                return "SUNSHADE";
            case BLIND_AUTO_CLOSE:
                return "AUTO BLIND";
            case PASSENGER_SEAT:
                return "SEAT PRESET";
            case REGEN:
                return "REGEN";
            case ONE_PEDAL:
                return "ONE-PEDAL";
            case RULE_SWITCH:
                return "RULES ON/OFF";
            case AWAY_LOCK:
                return "WALK-AWAY LOCK";
            case SENTRY:
                return "SENTRY";
            default:
                return a.label.toUpperCase(Locale.ROOT);
        }
    }

    // ----- the two-step pickers -----

    /** A trigger as offered after its subject was tapped. */
    static String choice(TriggerType t) {
        switch (t) {
            case PASSENGER_SEATED:
                return "Passenger gets in";
            case PASSENGER_LEFT:
                return "Passenger gets out";
            case PROFILE_SWITCHED:
                return "Driver profile switched";
            case SUBPROFILE_SELECTED:
                return "Sub profile selected";
            case CAMPING_ON:
                return "Camping on";
            case CAMPING_OFF:
                return "Camping off";
            case PET_ON:
                return "Pet mode on";
            case PET_OFF:
                return "Pet mode off";
            case GEAR_PARK:
                return "On (shifted into P)";
            case GEAR_LEFT_PARK:
                return "Off (moved out of P)";
            case GEAR_DRIVE:
                return "Forward (D)";
            case GEAR_REVERSE:
                return "Reverse (R)";
            case CHARGING_STARTED:
                return "On (starts charging)";
            case CHARGING_STOPPED:
                return "Off (stops charging)";
            case CHARGING_FINISHED:
                return "Finished";
            case PLACE_ARRIVED:
                return "Arrive there";
            case PLACE_LEFT:
                return "Leave there";
            case PLACE_PARKED:
                return "Park there";
            case PLACE_PARKED_AWAY:
                return "Park elsewhere";
            case BOOT_COMPLETED:
                return "Head unit starts";
            case SERVICE_STARTED:
                return "This app starts";
            case SCREEN_ON:
                return "Screen turns on";
            case POWER_CONNECTED:
                return "Head unit gets power";
            case TEMP_ABOVE:
                return "Rises above";
            case TEMP_BELOW:
                return "Falls below";
            case SPEED_ABOVE:
                return "Rises above";
            case SPEED_BELOW:
                return "Falls below";
            case SUNSHADE_OPENED:
                return "Opens";
            case SUNSHADE_CLOSED:
                return "Closes";
            default:
                return t.label;
        }
    }

    /** An action as offered after its category was tapped. */
    static String choice(ActionType a) {
        switch (a) {
            case PASSENGER_CLIMATE:
                return "Climate";
            case SET_DRIVE_MODE:
                return "Drive mode";
            case SET_PROFILE:
                return "Driver profile";
            case TAILGATE:
                return "Tailgate height";
            case WINDOWS:
                return "Windows";
            case CHARGE_UNLOCK:
                return "Charge port auto-unlock";
            case SUNSHADE:
                return "Sunshade";
            case BLIND_AUTO_CLOSE:
                return "Close blind with windows";
            case PASSENGER_SEAT:
                return "Passenger seat preset";
            case REGEN:
                return "Energy regeneration";
            case ONE_PEDAL:
                return "One-pedal driving";
            case RULE_SWITCH:
                return "Turn rules on or off";
            case AWAY_LOCK:
                return "Walk-away lock";
            case SENTRY:
                return "Sentry mode";
            case LAUNCH_APP:
                return "Open an app";
            case SET_VOLUME:
                return "Media volume";
            case NOTIFY:
                return "Show a notification";
            case WEBHOOK:
                return "Webhook (Home Assistant)";
            case LOG_MESSAGE:
                return "Write a log entry";
            default:
                return a.label;
        }
    }

    // ----- text shown on a tile -----

    /** The trigger line under the keyword, for example "CHARGING ON" or "AT 07:30". */
    static String triggerLine(Rule rule) {
        if (rule.trigger == TriggerType.TIME_OF_DAY) {
            String time = rule.triggerParams.get("time");
            if (time != null && !time.trim().isEmpty()) return "AT " + time.trim();
        }
        if (rule.trigger == TriggerType.DOOR_OPENED || rule.trigger == TriggerType.DOOR_CLOSED) {
            return doorTrigger(rule.trigger, rule.triggerParams.get("door"));
        }
        if (rule.trigger == TriggerType.WINDOW_OPENED || rule.trigger == TriggerType.WINDOW_CLOSED) {
            return windowTrigger(rule.trigger, rule.triggerParams.get("win"));
        }
        if (rule.trigger == TriggerType.PASSENGER_SEATED || rule.trigger == TriggerType.PASSENGER_LEFT) {
            return Seats.line(rule.triggerParams.get("seat"), rule.trigger == TriggerType.PASSENGER_SEATED, true);
        }
        if (rule.trigger == TriggerType.TEMP_ABOVE || rule.trigger == TriggerType.TEMP_BELOW) {
            String where = rule.triggerParams.get("where");
            String degrees = rule.triggerParams.get("degrees");
            return (where == null ? "CABIN" : where.trim().toUpperCase(Locale.ROOT))
                    + (rule.trigger == TriggerType.TEMP_ABOVE ? " ABOVE " : " BELOW ")
                    + (degrees == null ? "?" : degrees.trim()) + "\u00b0";
        }
        if (rule.trigger == TriggerType.SPEED_ABOVE || rule.trigger == TriggerType.SPEED_BELOW) {
            String kmh = rule.triggerParams.get("kmh");
            boolean above = rule.trigger == TriggerType.SPEED_ABOVE;
            String again;
            if (Speed.isJourney(rule.triggerParams.get("again"))) {
                again = " ONCE A TRIP";
            } else {
                int n;
                try {
                    n = Integer.parseInt(kmh == null ? "" : kmh.trim());
                } catch (NumberFormatException e) {
                    n = 0;
                }
                again = " \u00b7 RESET " + Math.round(Speed.resetAt(above, n,
                        rule.triggerParams.get(above ? Speed.RESET_BELOW : Speed.RESET_ABOVE)));
            }
            return "SPEED" + (rule.trigger == TriggerType.SPEED_ABOVE ? " ABOVE " : " BELOW ")
                    + (kmh == null ? "?" : kmh.trim()) + " KM/H" + again;
        }
        if (rule.trigger == TriggerType.PROFILE_SWITCHED) {
            String n = rule.triggerParams.get("profile");
            return Profiles.isAny(n) ? "ANY PROFILE" : "PROFILE " + n.trim();
        }
        if (rule.trigger == TriggerType.SUBPROFILE_SELECTED) {
            String n = rule.triggerParams.get("sub");
            return Profiles.isAny(n) ? "ANY SUB PROFILE" : "SUB PROFILE " + n.trim();
        }
        return trigger(rule.trigger);
    }

    // ----- doors and lock -----

    /** For example "DRIVER DOOR OPENS", "A DOOR OPENS" or "ALL DOORS CLOSED". */
    static String doorTrigger(TriggerType t, String door) {
        boolean all = door == null || door.trim().equalsIgnoreCase("All");
        String name = door == null ? "" : door.trim().toUpperCase(Locale.ROOT);
        if (t == TriggerType.DOOR_OPENED) return all ? "A DOOR OPENS" : name + " DOOR OPENS";
        return all ? "ALL DOORS CLOSED" : name + " DOOR CLOSES";
    }

    /** For example "DRIVER DOOR IS OPEN" or "ALL DOORS CLOSED". */
    static String doorCondition(ConditionType c, String door) {
        boolean all = door == null || door.trim().equalsIgnoreCase("All");
        String name = door == null ? "" : door.trim().toUpperCase(Locale.ROOT);
        switch (c) {
            case DOOR_IS_OPEN:
                return all ? "A DOOR IS OPEN" : name + " DOOR IS OPEN";
            case DOOR_IS_CLOSED:
                return all ? "ALL DOORS CLOSED" : name + " DOOR IS CLOSED";
            case CAR_IS_LOCKED:
                return "CAR IS LOCKED";
            case CAR_IS_UNLOCKED:
                return "CAR IS UNLOCKED";
            default:
                return condition(c);
        }
    }

    /** For example "DRIVER WINDOW OPENS", "A WINDOW OPENS" or "ALL WINDOWS CLOSED". */
    static String windowTrigger(TriggerType t, String window) {
        boolean all = window == null || window.trim().equalsIgnoreCase("All");
        String name = window == null ? "" : window.trim().toUpperCase(Locale.ROOT);
        if (t == TriggerType.WINDOW_OPENED) return all ? "A WINDOW OPENS" : name + " WINDOW OPENS";
        return all ? "ALL WINDOWS CLOSED" : name + " WINDOW CLOSES";
    }

    /** For example "DRIVER WINDOW IS OPEN" or "ALL WINDOWS CLOSED". */
    static String windowCondition(ConditionType c, String window) {
        boolean all = window == null || window.trim().equalsIgnoreCase("All");
        String name = window == null ? "" : window.trim().toUpperCase(Locale.ROOT);
        if (c == ConditionType.WINDOW_IS_OPEN) return all ? "A WINDOW IS OPEN" : name + " WINDOW IS OPEN";
        return all ? "ALL WINDOWS CLOSED" : name + " WINDOW IS CLOSED";
    }

    /** The state tiles of the second step for windows: 0 is open, 1 is closed. */
    static String windowState(boolean trigger, boolean all, int index) {
        if (index == 0) return trigger ? (all ? "A window opens" : "Opens") : (all ? "A window is open" : "Is open");
        return trigger ? (all ? "All windows closed" : "Closes") : (all ? "All windows closed" : "Is closed");
    }

    /** The line shown for any condition, for example "DRIVER DOOR IS OPEN" or "PARKED". */
    static String conditionLine(ConditionType c, Map<String, String> params) {
        switch (c) {
            case DOOR_IS_OPEN:
            case DOOR_IS_CLOSED:
            case CAR_IS_LOCKED:
            case CAR_IS_UNLOCKED:
                return doorCondition(c, params.get("door"));
            case WINDOW_IS_OPEN:
            case WINDOW_IS_CLOSED:
                return windowCondition(c, params.get("win"));
            case PASSENGER_IN:
            case PASSENGER_OUT:
                return Seats.line(params.get("seat"), c == ConditionType.PASSENGER_IN, false);
            case PROFILE_IS:
                return "PROFILE " + shown(params.get("profile")) + " IS ON";
            case SUBPROFILE_IS:
                return "SUB PROFILE " + shown(params.get("sub")) + " IS ON";
            case TEMPERATURE: {
                String where = params.get("where");
                String degrees = params.get("degrees");
                return (where == null ? "CABIN" : where.trim().toUpperCase(Locale.ROOT))
                        + ("Below".equalsIgnoreCase(params.get("is")) ? " BELOW " : " ABOVE ")
                        + (degrees == null ? "?" : degrees.trim()) + "\u00b0";
            }
            case SPEED: {
                String kmh = params.get("kmh");
                return "SPEED" + ("Below".equalsIgnoreCase(params.get("is")) ? " BELOW " : " ABOVE ")
                        + (kmh == null ? "?" : kmh.trim()) + " KM/H";
            }
            case SUNSHADE:
                return "SUNSHADE " + ("Open".equalsIgnoreCase(params.get("state")) ? "OPEN" : "CLOSED");
            case SENTRY:
                return "SENTRY " + ("Off".equalsIgnoreCase(params.get("state")) ? "OFF" : "ON");
            case RULE_STATE:
                return "A RULE IS " + ("Off".equalsIgnoreCase(params.get("state")) ? "OFF" : "ON");
            default:
                return condition(c);
        }
    }

    private static String shown(String number) {
        return number == null || number.trim().isEmpty() ? "?" : number.trim();
    }

    /** The state tiles of the second step, as the trigger or the condition would read. */
    static String doorState(boolean trigger, boolean all, int index) {
        switch (index) {
            case 0:
                return trigger ? (all ? "A door opens" : "Opens") : (all ? "A door is open" : "Is open");
            case 1:
                return trigger ? (all ? "All doors closed" : "Closes") : (all ? "All doors closed" : "Is closed");
            case 2:
                return trigger ? "Car locks" : "Car is locked";
            default:
                return trigger ? "Car unlocks" : "Car is unlocked";
        }
    }

    /** The big keyword on a tile, for example "VOLUME 40%" or "OPEN SPOTIFY". */
    static String actionLine(Context context, Rule rule) {
        switch (rule.action) {
            case SET_DRIVE_MODE: {
                String mode = rule.actionParams.get("mode");
                return mode == null || mode.trim().isEmpty() ? "DRIVE MODE" : mode.trim().toUpperCase(Locale.ROOT) + " MODE";
            }
            case SET_VOLUME: {
                String percent = rule.actionParams.get("percent");
                return percent == null || percent.trim().isEmpty() ? "VOLUME" : "VOLUME " + percent.trim() + "%";
            }
            case PASSENGER_CLIMATE: {
                PassengerClimate.Part part = PassengerClimate.Part.from(rule.actionParams.get("who"));
                String whose = part == PassengerClimate.Part.ALL ? "CABIN" : part.label.toUpperCase(Locale.ROOT);
                return whose + " CLIMATE";
            }
            case TAILGATE: {
                String height = rule.actionParams.get("percent");
                return height == null || height.trim().isEmpty() ? "TAILGATE" : "TAILGATE " + height.trim() + "%";
            }
            case WINDOWS: {
                String which = rule.actionParams.get("window");
                String percent = rule.actionParams.get("percent");
                boolean all = which == null || which.trim().equalsIgnoreCase("All");
                String name = all ? "WINDOWS" : which.trim().toUpperCase(Locale.ROOT) + " WINDOW";
                if (percent == null || percent.trim().isEmpty() || percent.trim().equals("0")) return "CLOSE " + name;
                return name + " " + percent.trim() + "%";
            }
            case SET_PROFILE: {
                Integer profile = Profiles.number(rule.actionParams.get("profile"));
                Integer sub = Profiles.number(rule.actionParams.get("sub"));
                if (profile == null && sub == null) return "PROFILE";
                if (sub == null) return "PROFILE " + profile;
                if (profile == null) return "SUB PROFILE " + sub;
                return "PROFILE " + profile + " / " + sub;
            }
            case CHARGE_UNLOCK: {
                Boolean on = ChargeUnlock.wanted(rule.actionParams.get("state"));
                return on == null ? "CHARGE PORT" : "PORT AUTO-UNLOCK " + (on ? "ON" : "OFF");
            }
            case SUNSHADE: {
                String percent = rule.actionParams.get("percent");
                if (percent == null || percent.trim().isEmpty() || percent.trim().equals("0")) return "CLOSE SUNSHADE";
                if (percent.trim().equals("100")) return "OPEN SUNSHADE";
                return "SUNSHADE " + percent.trim() + "%";
            }
            case REGEN: {
                String level = rule.actionParams.get("level");
                return level == null || level.trim().isEmpty() ? "REGEN" : "REGEN " + level.trim().toUpperCase(Locale.ROOT);
            }
            case ONE_PEDAL: {
                Boolean on = ChargeUnlock.wanted(rule.actionParams.get("state"));
                return on == null ? "ONE-PEDAL" : "ONE-PEDAL " + (on ? "ON" : "OFF");
            }
            case PASSENGER_SEAT: {
                String preset = rule.actionParams.get("preset");
                return "PASSENGER SEAT " + (preset == null ? "?" : preset.trim());
            }
            case BLIND_AUTO_CLOSE: {
                Boolean on = ChargeUnlock.wanted(rule.actionParams.get("state"));
                return on == null ? "AUTO BLIND" : "AUTO BLIND " + (on ? "ON" : "OFF");
            }
            case SENTRY: {
                Boolean on = ChargeUnlock.wanted(rule.actionParams.get("state"));
                return on == null ? "SENTRY" : "SENTRY " + (on ? "ON" : "OFF");
            }
            case AWAY_LOCK: {
                Boolean on = ChargeUnlock.wanted(rule.actionParams.get("state"));
                return on == null ? "WALK-AWAY LOCK" : "WALK-AWAY LOCK " + (on ? "ON" : "OFF");
            }
            case RULE_SWITCH: {
                String ids = rule.actionParams.get("rules");
                int count = 0;
                if (ids != null) for (String id : ids.split(",")) if (!id.trim().isEmpty()) count++;
                String state = rule.actionParams.get("state");
                String verb = "Toggle".equalsIgnoreCase(state) ? "TOGGLE" : "Off".equalsIgnoreCase(state) ? "OFF" : "ON";
                return count == 1 ? "1 RULE " + verb : count + " RULES " + verb;
            }
            case LAUNCH_APP: {
                String pkg = rule.actionParams.get("package");
                if (pkg == null || pkg.trim().isEmpty()) return "OPEN APP";
                return "OPEN " + appName(context, pkg.trim()).toUpperCase(Locale.ROOT);
            }
            default:
                return action(rule.action);
        }
    }

    /** The installed app's name, or the last part of the package name when it cannot be looked up. */
    static String appName(Context context, String packageName) {
        try {
            PackageManager pm = context.getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0));
            if (label != null && label.length() > 0) return label.toString();
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {
            // Fall through to the package name.
        }
        int dot = packageName.lastIndexOf('.');
        return dot >= 0 && dot < packageName.length() - 1 ? packageName.substring(dot + 1) : packageName;
    }

    /** True for a name this app made up, which must follow the rule when the rule is changed. */
    static boolean isAutoName(String name) {
        return name.contains(" \u00b7 ") && name.equals(name.toUpperCase(Locale.ROOT));
    }

    /** A name for a rule saved without one, so saving never has to be blocked by an empty name field. */
    static String autoName(Context context, Rule rule) {
        return actionLine(context, rule) + " · " + triggerLine(rule);
    }
}
