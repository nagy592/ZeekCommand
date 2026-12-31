package app.carrules.core;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Something that happened. Time events carry the minute they belong to so a rule fires once per minute. */
public final class TriggerEvent {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public final TriggerType type;
    /** Used by TIME_OF_DAY: the HH:mm the event represents. Otherwise null. */
    public final String value;
    /** If set, a rule ignores a second event with the same key. */
    public final String key;

    private TriggerEvent(TriggerType type, String value, String key) {
        this.type = type;
        this.value = value;
        this.key = key;
    }

    public static TriggerEvent of(TriggerType type) {
        return new TriggerEvent(type, null, null);
    }

    /** A location event belongs to one rule, whose id is the value. */
    public static TriggerEvent place(TriggerType type, String ruleId) {
        return new TriggerEvent(type, ruleId, null);
    }

    /** A door event; the value is the door's name, for example "Driver" or "All". */
    public static TriggerEvent door(TriggerType type, String door) {
        return new TriggerEvent(type, door, null);
    }

    /** A passenger event; the value is the seat's name, for example "Front" or "Rear left". */
    public static TriggerEvent seat(TriggerType type, String seat) {
        return new TriggerEvent(type, seat, null);
    }

    /** A driver profile event; the value is the profile or sub profile number, for example "2". */
    public static TriggerEvent profile(TriggerType type, String number) {
        return new TriggerEvent(type, number, null);
    }

    /** A window event; the value is the window's name, for example "Driver" or "All". */
    public static TriggerEvent window(TriggerType type, String window) {
        return new TriggerEvent(type, window, null);
    }

    /** A temperature reading; the value is where and the degrees, see Temperature. */
    public static TriggerEvent temperature(TriggerType type, String where, float reading) {
        return new TriggerEvent(type, Temperature.eventValue(where, reading), null);
    }

    /** A speed reading in km/h; see Speed. */
    public static TriggerEvent speed(TriggerType type, float kmh) {
        return new TriggerEvent(type, Speed.eventValue(kmh), null);
    }

    public static TriggerEvent time(LocalDateTime now) {
        return new TriggerEvent(TriggerType.TIME_OF_DAY, now.format(HH_MM), now.format(DAY_MINUTE));
    }
}
