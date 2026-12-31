package app.carrules;

import app.carrules.core.ActionType;
import app.carrules.core.ConditionType;
import app.carrules.core.ExtraCondition;
import app.carrules.core.Rule;
import app.carrules.core.TriggerType;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Converts rules to and from JSON for storage. */
final class RuleJson {
    private RuleJson() {}

    static JSONObject toJson(Rule r) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", r.id);
        o.put("name", r.name);
        o.put("enabled", r.enabled);
        o.put("trigger", r.trigger.id);
        o.put("triggerParams", mapToJson(r.triggerParams));
        o.put("condition", r.condition.id);
        o.put("conditionParams", mapToJson(r.conditionParams));
        if (!r.extras.isEmpty()) {
            JSONArray extras = new JSONArray();
            for (ExtraCondition extra : r.extras) {
                JSONObject e = new JSONObject();
                e.put("condition", extra.condition.id);
                e.put("params", mapToJson(extra.params));
                extras.put(e);
            }
            o.put("extras", extras);
        }
        o.put("action", r.action.id);
        o.put("actionParams", mapToJson(r.actionParams));
        if (r.elseParams != null) o.put("elseParams", mapToJson(r.elseParams));
        o.put("delaySeconds", r.delaySeconds);
        return o;
    }

    /** Throws if the stored rule uses a type this version does not know. */
    static Rule fromJson(JSONObject o) throws JSONException {
        Rule r = new Rule();
        r.id = o.getString("id");
        r.name = o.optString("name", "");
        r.enabled = o.optBoolean("enabled", true);
        r.trigger = require(TriggerType.fromId(o.getString("trigger")), "trigger");
        r.triggerParams = jsonToMap(o.optJSONObject("triggerParams"));
        r.conditionParams = jsonToMap(o.optJSONObject("conditionParams"));
        r.condition = require(ConditionType.fromStored(o.getString("condition"), r.conditionParams), "condition");
        JSONArray extras = o.optJSONArray("extras");
        if (extras != null) {
            for (int i = 0; i < extras.length(); i++) {
                JSONObject e = extras.getJSONObject(i);
                Map<String, String> params = jsonToMap(e.optJSONObject("params"));
                ConditionType type = require(ConditionType.fromStored(e.getString("condition"), params), "condition");
                r.extras.add(new ExtraCondition(type, params));
            }
        }
        r.action = require(ActionType.fromId(o.getString("action")), "action");
        r.actionParams = jsonToMap(o.optJSONObject("actionParams"));
        if (o.optJSONObject("elseParams") != null) r.elseParams = jsonToMap(o.optJSONObject("elseParams"));
        r.delaySeconds = o.optInt("delaySeconds", 0);
        return r;
    }

    private static <T> T require(T value, String what) throws JSONException {
        if (value == null) throw new JSONException("Unknown " + what + " type");
        return value;
    }

    private static JSONObject mapToJson(Map<String, String> map) throws JSONException {
        JSONObject o = new JSONObject();
        for (Map.Entry<String, String> e : map.entrySet()) {
            o.put(e.getKey(), e.getValue());
        }
        return o;
    }

    private static Map<String, String> jsonToMap(JSONObject o) {
        Map<String, String> map = new LinkedHashMap<String, String>();
        if (o == null) return map;
        Iterator<String> keys = o.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            map.put(k, o.optString(k, ""));
        }
        return map;
    }
}
