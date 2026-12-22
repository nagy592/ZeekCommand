package app.carrules;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Keeps Wi-Fi networks for a head unit that forgets passwords. Names and passwords stay in this app's
 * private storage and are handed to Android as "network suggestions", so that Android joins a network by
 * itself. Android, not this app, decides which connection the car uses.
 */
final class HomeWifi {
    private static final String PREFS = "zeekcontrol_wifi";
    private static final String KEY_LIST = "networks";
    // 0.6.5 kept a single network under these two.
    private static final String KEY_NAME = "name";
    private static final String KEY_PASSWORD = "password";

    private HomeWifi() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String stored(Context context) {
        SharedPreferences prefs = prefs(context);
        String list = prefs.getString(KEY_LIST, null);
        if (list != null) return list;
        String name = prefs.getString(KEY_NAME, "");
        return name.isEmpty() ? "[]" : with("[]", name, prefs.getString(KEY_PASSWORD, ""));
    }

    private static void store(Context context, String list) {
        prefs(context).edit().clear().putString(KEY_LIST, list).apply();
    }

    /** The stored networks as {name, password} pairs, in the order they were added. */
    static List<String[]> parse(String list) {
        List<String[]> networks = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(list);
            for (int i = 0; i < array.length(); i++) {
                JSONObject network = array.getJSONObject(i);
                networks.add(new String[] {network.getString("name"), network.getString("password")});
            }
        } catch (JSONException e) {
            // A damaged list reads as far as it can.
        }
        return networks;
    }

    private static String format(List<String[]> networks) {
        JSONArray array = new JSONArray();
        try {
            for (String[] network : networks) {
                array.put(new JSONObject().put("name", network[0]).put("password", network[1]));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return array.toString();
    }

    /** The list with this network added, or with its password replaced if the name is already there. */
    static String with(String list, String name, String password) {
        List<String[]> networks = parse(list);
        for (String[] network : networks) {
            if (network[0].equals(name)) {
                network[1] = password;
                return format(networks);
            }
        }
        networks.add(new String[] {name, password});
        return format(networks);
    }

    static String without(String list, String name) {
        List<String[]> networks = parse(list);
        networks.removeIf(network -> network[0].equals(name));
        return format(networks);
    }

    static List<String> names(Context context) {
        List<String> names = new ArrayList<>();
        for (String[] network : parse(stored(context))) names.add(network[0]);
        return names;
    }

    /** Adds a network to the list and offers it. Returns what happened, in words. */
    static String save(Context context, String name, String password) {
        if (name.isEmpty()) return "Type the Wi-Fi name first.";
        if (password.length() < 8 || password.length() > 63) return "A Wi-Fi password has 8 to 63 characters.";
        // Start again from nothing, so that a changed password replaces the old one.
        withdraw(context);
        store(context, with(stored(context), name, password));
        return offer(context);
    }

    static String remove(Context context, String name) {
        withdraw(context);
        store(context, without(stored(context), name));
        offer(context);
        return "Removed " + name + ".";
    }

    /** Hands the stored networks to Android. Returns what happened, or null if none are stored. */
    static String offer(Context context) {
        List<String[]> networks = parse(stored(context));
        if (networks.isEmpty()) return null;
        if (Build.VERSION.SDK_INT < 29) return "This head unit's Android is too old for this.";
        try {
            // One at a time, so that one network Android already has does not hold back the others.
            for (String[] network : networks) {
                WifiNetworkSuggestion suggestion = new WifiNetworkSuggestion.Builder()
                        .setSsid(network[0])
                        .setWpa2Passphrase(network[1])
                        .build();
                int status = wifi(context).addNetworkSuggestions(Collections.singletonList(suggestion));
                if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED) {
                    return "Android says this app may not add networks.";
                }
                if (status != WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS
                        && status != WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE) {
                    return "Android refused " + network[0] + " (code " + status + ").";
                }
            }
            return "Android accepted " + networks.size() + (networks.size() == 1 ? " network." : " networks.")
                    + " If it asks, say yes.";
        } catch (RuntimeException e) {
            return "Could not add the network: " + e.getMessage();
        }
    }

    private static void withdraw(Context context) {
        if (Build.VERSION.SDK_INT < 29 || names(context).isEmpty()) return;
        try {
            // An empty list means every suggestion this app has made.
            wifi(context).removeNetworkSuggestions(new ArrayList<WifiNetworkSuggestion>());
        } catch (RuntimeException ignored) {
            // Nothing to take back.
        }
    }

    private static WifiManager wifi(Context context) {
        return (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
    }

    static String kind(NetworkCapabilities capabilities) {
        if (capabilities == null) return "nothing";
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "mobile data";
        return "another kind of connection";
    }

    /** What the internet is going over right now. */
    static String inUse(Context context) {
        try {
            ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network active = manager.getActiveNetwork();
            return kind(active == null ? null : manager.getNetworkCapabilities(active));
        } catch (RuntimeException e) {
            return "unknown";
        }
    }
}
