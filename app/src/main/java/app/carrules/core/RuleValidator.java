package app.carrules.core;

import java.util.Map;
import java.util.regex.Pattern;

/** Checks a rule before it is saved. Returns a message for the first problem found, or null if the rule is fine. */
public final class RuleValidator {
    private static final Pattern HH_MM = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    private RuleValidator() {}

    public static String validate(Rule rule) {
        if (rule.name == null || rule.name.trim().isEmpty()) return "Give the rule a name.";
        if (rule.trigger == null || rule.condition == null || rule.action == null) return "Pick a trigger, condition and action.";
        if (rule.delaySeconds < 0 || rule.delaySeconds > 3600) return "Delay must be between 0 and 3600 seconds.";

        String error = checkParams(rule.trigger.params(), rule.triggerParams);
        if (error != null) return error;
        error = checkParams(rule.condition.params(), rule.conditionParams);
        if (error != null) return error;
        for (ExtraCondition extra : rule.extras) {
            if (extra.condition == null || extra.condition == ConditionType.ALWAYS) return "A further condition is not set up.";
            error = checkParams(extra.condition.params(), extra.params);
            if (error != null) return error;
        }
        error = checkParams(rule.action.params(), rule.actionParams);
        if (error != null) return error;
        if (rule.elseParams != null) {
            if (!Rule.elseAllowed(rule.trigger, rule.action)) {
                return "ELSE only works with parking at a saved place, and not with climate or drive mode.";
            }
            error = checkParams(rule.action.params(), rule.elseParams);
            if (error != null) return "ELSE: " + error;
        }
        if (rule.action == ActionType.SET_PROFILE
                && Profiles.number(rule.actionParams.get("profile")) == null
                && Profiles.number(rule.actionParams.get("sub")) == null) {
            return "Pick a driver profile or a sub profile (not Keep for both).";
        }
        String speed = checkSpeedReset(rule);
        if (speed != null) return speed;
        if (rule.action == ActionType.PASSENGER_CLIMATE && !PassengerClimate.hasSettings(
                PassengerClimate.decode(rule.actionParams.get("saved")),
                PassengerClimate.Part.from(rule.actionParams.get("who")))) {
            return "Press SAVE CURRENT first.";
        }
        return null;
    }

    /** A speed rule's reset limit must be 70 % of its speed or less (rising), or 150 % or more (falling). */
    private static String checkSpeedReset(Rule rule) {
        if (rule.trigger != TriggerType.SPEED_ABOVE && rule.trigger != TriggerType.SPEED_BELOW) return null;
        if (Speed.isJourney(rule.triggerParams.get("again"))) return null;
        boolean above = rule.trigger == TriggerType.SPEED_ABOVE;
        String raw = rule.triggerParams.get(above ? Speed.RESET_BELOW : Speed.RESET_ABOVE);
        if (raw == null || raw.trim().isEmpty()) return null;
        int kmh;
        int reset;
        try {
            kmh = Integer.parseInt(rule.triggerParams.get("kmh").trim());
            reset = Integer.parseInt(raw.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return null;
        }
        if (Speed.resetAllowed(above, kmh, reset)) return null;
        int bound = Speed.resetBound(above, kmh);
        return above ? "Reset limit must be " + bound + " km/h or less (70% of " + kmh + ")."
                : "Reset limit must be " + bound + " km/h or more (50% over " + kmh + ").";
    }

    private static String checkParams(ParamDef[] defs, Map<String, String> values) {
        for (ParamDef def : defs) {
            String raw = values == null ? null : values.get(def.key);
            String value = raw == null ? "" : raw.trim();
            if (value.isEmpty()) {
                // A rule saved before seats existed has no seat; that means the front passenger.
                if ("seat".equals(def.key)) continue;
                if (def.kind == ParamDef.Kind.CLIMATE) return "Press SAVE CURRENT first.";
                if (def.kind == ParamDef.Kind.PLACES) return "Press ADD CURRENT LOCATION first.";
                if (def.kind == ParamDef.Kind.RULE) return "Pick a rule (" + def.label + ").";
                if (def.kind == ParamDef.Kind.RULES) return "Pick at least one rule.";
                if (def.required) return def.label + " is required.";
                continue;
            }
            switch (def.kind) {
                case TIME:
                    if (!HH_MM.matcher(value).matches()) return def.label + ": use 24-hour HH:mm, for example 07:30.";
                    break;
                case INT:
                    int n;
                    try {
                        n = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        return def.label + " must be a whole number.";
                    }
                    if (n < def.min || n > def.max) return def.label + " must be between " + def.min + " and " + def.max + ".";
                    break;
                case URL:
                    boolean schemeOk = value.startsWith("http://") || value.startsWith("https://");
                    if (!schemeOk || value.length() > 2000 || value.indexOf(' ') >= 0) {
                        return def.label + " must start with http:// or https:// and contain no spaces.";
                    }
                    break;
                case CHOICE:
                    boolean found = false;
                    for (String c : def.choices) {
                        if (c.equals(value)) found = true;
                    }
                    if (!found) return def.label + " has an invalid choice.";
                    break;
                case TEXT:
                default:
                    break;
            }
        }
        return null;
    }
}
