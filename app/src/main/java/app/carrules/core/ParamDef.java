package app.carrules.core;

/** Describes one editable parameter of a trigger, condition or action. */
public final class ParamDef {
    public enum Kind { TEXT, TIME, INT, URL, CHOICE, CLIMATE, PLACES, RULE, RULES }

    public final String key;
    public final String label;
    public final String hint;
    public final Kind kind;
    public final String[] choices;
    public final boolean required;
    public final String defaultValue;
    public final int min;
    public final int max;

    private ParamDef(String key, String label, String hint, Kind kind, String[] choices,
                     boolean required, String defaultValue, int min, int max) {
        this.key = key;
        this.label = label;
        this.hint = hint;
        this.kind = kind;
        this.choices = choices;
        this.required = required;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
    }

    public static ParamDef text(String key, String label, String hint, boolean required) {
        return new ParamDef(key, label, hint, Kind.TEXT, null, required, null, 0, 0);
    }

    public static ParamDef time(String key, String label) {
        return new ParamDef(key, label, "07:30", Kind.TIME, null, true, null, 0, 0);
    }

    public static ParamDef integer(String key, String label, int min, int max, String defaultValue) {
        return new ParamDef(key, label, min + " to " + max, Kind.INT, null, true, defaultValue, min, max);
    }

    /** A whole number that may be left empty (then a sensible default is used). */
    public static ParamDef optionalInteger(String key, String label, String hint, int min, int max) {
        return new ParamDef(key, label, hint, Kind.INT, null, false, null, min, max);
    }

    public static ParamDef url(String key, String label, String hint) {
        return new ParamDef(key, label, hint, Kind.URL, null, true, null, 0, 0);
    }

    /** The passenger settings read from the car, stored in the rule as text. */
    public static ParamDef climate(String key, String label) {
        return new ParamDef(key, label, null, Kind.CLIMATE, null, true, null, 0, 0);
    }

    /** Saved places, stored in the rule as text. */
    public static ParamDef places(String key, String label) {
        return new ParamDef(key, label, null, Kind.PLACES, null, true, null, 0, 0);
    }

    /** One of the saved rules, stored by its id. */
    public static ParamDef rule(String key, String label) {
        return new ParamDef(key, label, null, Kind.RULE, null, true, null, 0, 0);
    }

    /** Several of the saved rules, stored as their ids separated by commas. */
    public static ParamDef rules(String key, String label) {
        return new ParamDef(key, label, null, Kind.RULES, null, true, null, 0, 0);
    }

    public static ParamDef choice(String key, String label, String defaultValue, String... choices) {
        return new ParamDef(key, label, null, Kind.CHOICE, choices, true, defaultValue, 0, 0);
    }
}
