package app.carrules;

import android.content.Context;
import android.content.SharedPreferences;
import app.carrules.core.Rule;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** Keeps the rules in private app storage. Rules never leave the device. */
final class RuleStore {
    private static final String PREFS = "car_rules";
    private static final String KEY_RULES = "rules_json";
    private static final String KEY_AUTOSTART = "autostart";

    private final SharedPreferences prefs;

    RuleStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    synchronized List<Rule> load() {
        List<Rule> out = new ArrayList<Rule>();
        String json = prefs.getString(KEY_RULES, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                try {
                    out.add(RuleJson.fromJson(array.getJSONObject(i)));
                } catch (JSONException skipBrokenRule) {
                    // A rule written by a different app version is skipped rather than breaking the list.
                }
            }
        } catch (JSONException e) {
            // Unreadable storage is treated as empty.
        }
        return out;
    }

    synchronized Rule find(String id) {
        for (Rule r : load()) {
            if (r.id.equals(id)) return r;
        }
        return null;
    }

    synchronized void upsert(Rule rule) {
        List<Rule> all = load();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(rule.id)) {
                all.set(i, rule);
                replaced = true;
            }
        }
        if (!replaced) all.add(rule);
        save(all);
    }

    synchronized void delete(String id) {
        List<Rule> all = load();
        List<Rule> kept = new ArrayList<Rule>();
        for (Rule r : all) {
            if (!r.id.equals(id)) kept.add(r);
        }
        save(kept);
    }

    private void save(List<Rule> rules) {
        JSONArray array = new JSONArray();
        try {
            for (Rule r : rules) {
                array.put(RuleJson.toJson(r));
            }
        } catch (JSONException e) {
            throw new IllegalStateException("Could not save rules", e);
        }
        prefs.edit().putString(KEY_RULES, array.toString()).apply();
    }

    /** Calls back (on the main thread) whenever the saved rules change, for example from a rule's action. */
    void listen(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    void unlisten(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
    }

    static boolean isRulesKey(String key) {
        return KEY_RULES.equals(key);
    }

    boolean autostart() {
        return prefs.getBoolean(KEY_AUTOSTART, true);
    }

    void setAutostart(boolean value) {
        prefs.edit().putBoolean(KEY_AUTOSTART, value).apply();
    }
}
