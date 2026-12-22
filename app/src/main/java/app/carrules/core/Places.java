package app.carrules.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The saved places of a location rule, kept as "lat,lon,name;lat,lon". The name is optional. */
public final class Places {
    private Places() {}

    public static boolean isPlaceTrigger(TriggerType t) {
        return t == TriggerType.PLACE_ARRIVED || t == TriggerType.PLACE_LEFT
                || t == TriggerType.PLACE_PARKED || t == TriggerType.PLACE_PARKED_AWAY;
    }

    public static List<double[]> parse(String text) {
        List<double[]> places = new ArrayList<double[]>();
        if (text == null) return places;
        for (String part : text.split(";")) {
            String[] pair = part.split(",", 3);
            if (pair.length < 2) continue;
            try {
                double lat = Double.parseDouble(pair[0].trim());
                double lon = Double.parseDouble(pair[1].trim());
                if (Math.abs(lat) <= 90 && Math.abs(lon) <= 180) places.add(new double[] {lat, lon});
            } catch (NumberFormatException ignored) {
                // A damaged entry is left out.
            }
        }
        return places;
    }

    /** The names that go with {@link #parse}, in the same order; empty where none was given. */
    public static List<String> names(String text) {
        List<String> names = new ArrayList<String>();
        if (text == null) return names;
        for (String part : text.split(";")) {
            if (parse(part).isEmpty()) continue;
            String[] pieces = part.split(",", 3);
            names.add(pieces.length == 3 ? pieces[2] : "");
        }
        return names;
    }

    /** Positions only. */
    public static String encode(List<double[]> places) {
        return encode(places, new ArrayList<String>());
    }

    public static String encode(List<double[]> places, List<String> names) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < places.size(); i++) {
            if (sb.length() > 0) sb.append(';');
            sb.append(String.format(Locale.ROOT, "%.5f,%.5f", places.get(i)[0], places.get(i)[1]));
            String name = i < names.size() ? clean(names.get(i)) : "";
            if (!name.isEmpty()) sb.append(',').append(name);
        }
        return sb.toString();
    }

    /** The two marks that separate the saved text cannot be part of a name. */
    private static String clean(String name) {
        return name == null ? "" : name.replace(';', ' ').replace(',', ' ').trim();
    }

    public static double metres(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371000.0 * 2 * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }
}
