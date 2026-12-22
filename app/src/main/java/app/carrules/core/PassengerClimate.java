package app.carrules.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Remembers comfort settings of one part of the cabin, or all of it, and puts them back. Only the settings
 * listed here are ever written. All of them are comfort settings.
 */
public final class PassengerClimate {
    // Zones, as read on a right-hand-drive 7X. Temperature, airflow and vents count the passenger as 0x1
    // and the driver as 0x4. The seat functions number the front seats the other way round: with the driver
    // on auto and the passenger set by hand, 0x1 read as auto and 0x4 read the passenger's levels.
    // Rear is 0x10 left, 0x40 right and 0x80 for the whole row; the whole front row is 0x8.

    /** Which part of the cabin a rule looks after. */
    public enum Part {
        PASSENGER("Passenger"), DRIVER("Driver"), REAR("Rear"), ALL("All");

        public final String label;

        Part(String label) {
            this.label = label;
        }

        /** Rules made before there was a choice were for the passenger. */
        public static Part from(String label) {
            for (Part part : values()) {
                if (part.label.equals(label)) return part;
            }
            return PASSENGER;
        }
    }

    private enum Kind { VENT, AIRFLOW, FAN, TEMPERATURE, AUTO, LEVEL }

    public enum Item {
        VENTS("vents", "Side vent", 0x10120300, 0x1, Kind.VENT, Part.PASSENGER, null),
        CENTRE_VENT("centre_vent", "Centre vent", 0x10120300, 0x4, Kind.VENT, Part.PASSENGER, null),
        AIRFLOW("airflow", "Airflow mode", 0x10070100, 0x1, Kind.AIRFLOW, Part.PASSENGER, null),
        /** The car has one fan for the whole front, so it goes with either front seat. */
        FRONT_FAN("fan_front", "Front fan", 0x10020100, 0x8, Kind.FAN, null, null),
        TEMPERATURE("temperature", "Temperature", 0x10060100, 0x1, Kind.TEMPERATURE, Part.PASSENGER, null),
        // The keys of the seat settings changed when their side was corrected, so that values saved from
        // the driver's seat by an earlier version are never applied to the passenger.
        AUTO_HEAT("p_auto_heat", "Auto seat heating", 0x2D470100, 0x4, Kind.AUTO, Part.PASSENGER, null),
        AUTO_VENT("p_auto_vent", "Auto seat ventilation", 0x2D470200, 0x4, Kind.AUTO, Part.PASSENGER, null),
        SEAT_HEAT("p_seat_heat", "Seat heating", 0x10050200, 0x4, Kind.LEVEL, Part.PASSENGER, AUTO_HEAT),
        SEAT_VENT("p_seat_vent", "Seat ventilation", 0x10050100, 0x4, Kind.LEVEL, Part.PASSENGER, AUTO_VENT),

        D_CENTRE_VENT("d_centre_vent", "Driver centre vent", 0x10120300, 0x10, Kind.VENT, Part.DRIVER, null),
        D_VENTS("d_vents", "Driver side vent", 0x10120300, 0x40, Kind.VENT, Part.DRIVER, null),
        D_AIRFLOW("d_airflow", "Driver airflow mode", 0x10070100, 0x4, Kind.AIRFLOW, Part.DRIVER, null),
        D_TEMPERATURE("d_temperature", "Driver temperature", 0x10060100, 0x4, Kind.TEMPERATURE, Part.DRIVER, null),
        D_AUTO_HEAT("d_auto_heat", "Driver auto seat heating", 0x2D470100, 0x1, Kind.AUTO, Part.DRIVER, null),
        D_AUTO_VENT("d_auto_vent", "Driver auto seat ventilation", 0x2D470200, 0x1, Kind.AUTO, Part.DRIVER, null),
        D_SEAT_HEAT("d_seat_heat", "Driver seat heating", 0x10050200, 0x1, Kind.LEVEL, Part.DRIVER, D_AUTO_HEAT),
        D_SEAT_VENT("d_seat_vent", "Driver seat ventilation", 0x10050100, 0x1, Kind.LEVEL, Part.DRIVER, D_AUTO_VENT),

        R_VENT_LEFT("r_vent_l", "Rear left vent", 0x10150600, 0x10, Kind.VENT, Part.REAR, null),
        R_VENT_RIGHT("r_vent_r", "Rear right vent", 0x10150600, 0x40, Kind.VENT, Part.REAR, null),
        R_AIRFLOW("r_airflow", "Rear airflow mode", 0x10070100, 0x80, Kind.AIRFLOW, Part.REAR, null),
        R_FAN("r_fan", "Rear fan", 0x10020100, 0x80, Kind.FAN, Part.REAR, null),
        R_TEMP_LEFT("r_temp_l", "Rear left temperature", 0x10060100, 0x10, Kind.TEMPERATURE, Part.REAR, null),
        R_TEMP_RIGHT("r_temp_r", "Rear right temperature", 0x10060100, 0x40, Kind.TEMPERATURE, Part.REAR, null),
        R_AUTO_HEAT_LEFT("r_auto_heat_l", "Rear left auto seat heating", 0x2D470100, 0x10, Kind.AUTO, Part.REAR, null),
        R_AUTO_HEAT_RIGHT("r_auto_heat_r", "Rear right auto seat heating", 0x2D470100, 0x40, Kind.AUTO, Part.REAR, null),
        R_HEAT_LEFT("r_seat_heat_l", "Rear left seat heating", 0x10050200, 0x10, Kind.LEVEL, Part.REAR,
                R_AUTO_HEAT_LEFT),
        R_HEAT_RIGHT("r_seat_heat_r", "Rear right seat heating", 0x10050200, 0x40, Kind.LEVEL, Part.REAR,
                R_AUTO_HEAT_RIGHT);

        private static final int FAN_AUTO = 0x0A;
        private static final int AIRFLOW_AUTO = 0x10070108;

        public final String key;
        private final String name;
        public final int function;
        public final int zone;
        public final boolean decimal;
        private final Kind kind;
        /** Null for the front fan, which belongs to both front seats. */
        private final Part owner;
        /** For a seat level: the auto switch that takes it over. */
        private final Item auto;

        Item(String key, String name, int function, int zone, Kind kind, Part owner, Item auto) {
            this.key = key;
            this.name = name;
            this.function = function;
            this.zone = zone;
            this.kind = kind;
            this.decimal = kind == Kind.TEMPERATURE;
            this.owner = owner;
            this.auto = auto;
        }

        public boolean in(Part part) {
            return part == Part.ALL || owner == part || (owner == null && part != Part.REAR);
        }

        /** The name as listed: under "All" the passenger's settings have to say whose they are. */
        public String label(Part part) {
            if (part != Part.ALL || owner != Part.PASSENGER) return name;
            return "Passenger " + Character.toLowerCase(name.charAt(0)) + name.substring(1);
        }

        String show(Number value) {
            if (decimal) return value.floatValue() + "\u00b0";
            int v = value.intValue();
            if (kind == Kind.VENT) return v == 0 ? "closed" : "open";
            if (v == 0) return "off";
            if (kind == Kind.AUTO) return "on";
            if (kind == Kind.AIRFLOW) return v == AIRFLOW_AUTO ? "auto" : "mode " + (v & 0xFF);
            if (kind == Kind.FAN && (v & 0xFF) == FAN_AUTO) return "auto";
            return "level " + (v & 0xFF);
        }
    }

    /** The car, as far as this needs it. Reads give null when the car has nothing to say. */
    public interface Car {
        Number read(Item item) throws Exception;

        void write(Item item, Number value) throws Exception;
    }

    public interface Pause {
        void forTheCarToAct() throws InterruptedException;
    }

    public static final class Result {
        public final boolean ok;
        public final String text;

        Result(boolean ok, String text) {
            this.ok = ok;
            this.text = text;
        }
    }

    private PassengerClimate() {}

    /** Reads what that part of the cabin is set to now. Settings the car does not report are left out. */
    public static Map<Item, Number> readAll(Car car, Part part) {
        Map<Item, Number> values = new LinkedHashMap<Item, Number>();
        for (Item item : Item.values()) {
            if (!item.in(part)) continue;
            Number value = quietly(car, item);
            if (value != null) values.put(item, value);
        }
        return values;
    }

    /** The saved settings that belong to that part, in the usual order. */
    public static Map<Item, Number> only(Map<Item, Number> values, Part part) {
        Map<Item, Number> out = new LinkedHashMap<Item, Number>();
        for (Item item : Item.values()) {
            if (item.in(part) && values.containsKey(item)) out.put(item, values.get(item));
        }
        return out;
    }

    /** A fresh reading of one part replaces what was saved for it; other parts are kept. */
    public static Map<Item, Number> merge(Map<Item, Number> saved, Map<Item, Number> read, Part part) {
        Map<Item, Number> out = new LinkedHashMap<Item, Number>();
        for (Item item : Item.values()) {
            Map<Item, Number> from = item.in(part) ? read : saved;
            if (from.containsKey(item)) out.put(item, from.get(item));
        }
        return out;
    }

    /** True if something is saved for that part itself; the shared fan alone does not count. */
    public static boolean hasSettings(Map<Item, Number> saved, Part part) {
        for (Item item : saved.keySet()) {
            if (item.owner != null && item.in(part)) return true;
        }
        return false;
    }

    /** Names of the settings of that part that are not in the saved list, for example added by an update. */
    public static String missing(Map<Item, Number> saved, Part part) {
        List<String> names = new ArrayList<String>();
        for (Item item : Item.values()) {
            if (item.in(part) && !saved.containsKey(item)) names.add(item.label(part));
        }
        return join(names, ", ");
    }

    /**
     * Changes only what differs, then reads each back, because the car accepting a command proves little.
     * The auto switches go first, so that turning auto off cannot undo a level set afterwards.
     */
    public static Result apply(Car car, Map<Item, Number> saved, Part part, Pause pause)
            throws InterruptedException {
        Map<Item, Number> wanted = only(saved, part);
        if (wanted.isEmpty()) return new Result(false, "Nothing saved yet. Press SAVE CURRENT first.");
        List<String> lines = new ArrayList<String>();
        List<Item> autos = new ArrayList<Item>();
        List<Item> others = new ArrayList<Item>();
        for (Item item : wanted.keySet()) {
            if (item.kind == Kind.AUTO) {
                autos.add(item);
            } else if (leftToAuto(item, wanted)) {
                lines.add(item.label(part) + ": left to auto");
            } else {
                others.add(item);
            }
        }
        boolean ok = change(car, autos, wanted, part, pause, lines);
        ok &= change(car, others, wanted, part, pause, lines);
        return new Result(ok, join(lines, "\n"));
    }

    /** With auto on, the car picks the level, so a saved level must not be sent. */
    private static boolean leftToAuto(Item item, Map<Item, Number> wanted) {
        Number value = item.auto == null ? null : wanted.get(item.auto);
        return value != null && value.intValue() != 0;
    }

    private static boolean change(Car car, List<Item> items, Map<Item, Number> wanted, Part part,
            Pause pause, List<String> lines) throws InterruptedException {
        List<Item> sent = new ArrayList<Item>();
        boolean ok = true;
        for (Item item : items) {
            Number now = quietly(car, item);
            if (now == null) {
                ok = false;
                lines.add(item.label(part) + ": the car is not answering");
            } else if (same(now, wanted.get(item))) {
                lines.add(item.label(part) + ": already " + item.show(now));
            } else {
                try {
                    car.write(item, wanted.get(item));
                    sent.add(item);
                } catch (Exception e) {
                    ok = false;
                    lines.add(item.label(part) + ": the car refused (" + e.getMessage() + ")");
                }
            }
        }
        if (!sent.isEmpty()) pause.forTheCarToAct();
        for (Item item : sent) {
            Number after = quietly(car, item);
            if (after != null && same(after, wanted.get(item))) {
                lines.add(item.label(part) + ": now " + item.show(after));
            } else {
                ok = false;
                lines.add(item.label(part) + ": DID NOT CHANGE (still "
                        + (after == null ? "unknown" : item.show(after)) + ")");
            }
        }
        return ok;
    }

    public static String describe(Map<Item, Number> values, Part part) {
        List<String> lines = new ArrayList<String>();
        for (Map.Entry<Item, Number> entry : values.entrySet()) {
            lines.add(entry.getKey().label(part) + ": " + entry.getKey().show(entry.getValue()));
        }
        return join(lines, "\n");
    }

    public static String encode(Map<Item, Number> values) {
        List<String> parts = new ArrayList<String>();
        for (Map.Entry<Item, Number> entry : values.entrySet()) {
            parts.add(entry.getKey().key + "=" + entry.getValue());
        }
        return join(parts, ";");
    }

    public static Map<Item, Number> decode(String text) {
        Map<Item, Number> values = new LinkedHashMap<Item, Number>();
        for (String part : text.split(";")) {
            int at = part.indexOf('=');
            if (at < 0) continue;
            for (Item item : Item.values()) {
                if (!item.key.equals(part.substring(0, at))) continue;
                try {
                    String number = part.substring(at + 1);
                    if (item.decimal) {
                        values.put(item, Float.valueOf(number));
                    } else {
                        values.put(item, Integer.valueOf(number));
                    }
                } catch (NumberFormatException ignored) {
                    // A damaged entry is left out.
                }
            }
        }
        return values;
    }

    private static Number quietly(Car car, Item item) {
        try {
            return car.read(item);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean same(Number a, Number b) {
        return Math.abs(a.doubleValue() - b.doubleValue()) < 0.05;
    }

    private static String join(List<String> parts, String with) {
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (sb.length() > 0) sb.append(with);
            sb.append(part);
        }
        return sb.toString();
    }
}
