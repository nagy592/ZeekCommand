package app.carrules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import app.carrules.core.ActionType;
import app.carrules.core.ConditionType;
import app.carrules.core.Rule;
import app.carrules.core.TriggerType;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

public class RuleJsonTest {

    @Test
    public void roundTripKeepsEverything() throws Exception {
        Rule r = Rule.create("Morning volume");
        r.enabled = false;
        r.trigger = TriggerType.TIME_OF_DAY;
        r.triggerParams.put("time", "07:30");
        r.condition = ConditionType.COOLDOWN;
        r.conditionParams.put("minutes", "15");
        r.action = ActionType.WEBHOOK;
        r.actionParams.put("url", "http://homeassistant.local:8123/api/webhook/x");
        r.actionParams.put("method", "POST");
        r.delaySeconds = 12;

        Rule back = RuleJson.fromJson(new JSONObject(RuleJson.toJson(r).toString()));

        assertEquals(r.id, back.id);
        assertEquals("Morning volume", back.name);
        assertEquals(false, back.enabled);
        assertEquals(TriggerType.TIME_OF_DAY, back.trigger);
        assertEquals("07:30", back.triggerParams.get("time"));
        assertEquals(ConditionType.COOLDOWN, back.condition);
        assertEquals("15", back.conditionParams.get("minutes"));
        assertEquals(ActionType.WEBHOOK, back.action);
        assertEquals("POST", back.actionParams.get("method"));
        assertEquals(12, back.delaySeconds);
    }

    @Test
    public void elseValuesSurviveStorage() throws Exception {
        Rule r = Rule.create("Home tailgate");
        r.trigger = TriggerType.PLACE_PARKED;
        r.action = ActionType.TAILGATE;
        r.actionParams.put("percent", "85");
        r.elseParams = new java.util.LinkedHashMap<String, String>();
        r.elseParams.put("percent", "100");
        Rule back = RuleJson.fromJson(new JSONObject(RuleJson.toJson(r).toString()));
        assertEquals("100", back.elseParams.get("percent"));
        r.elseParams = null;
        back = RuleJson.fromJson(new JSONObject(RuleJson.toJson(r).toString()));
        assertEquals(null, back.elseParams);
    }

    @Test
    public void unknownTypeIsRejectedSoTheStoreCanSkipIt() throws Exception {
        JSONObject o = RuleJson.toJson(Rule.create("x"));
        o.put("action", "teleport");
        try {
            RuleJson.fromJson(o);
            assertTrue("expected a JSONException", false);
        } catch (JSONException expected) {
            assertTrue(expected.getMessage().contains("action"));
        }
    }

    @Test
    public void furtherConditionsSurviveStorage() throws Exception {
        Rule r = Rule.create("Doors and windows");
        r.condition = ConditionType.ONLY_IF_PARKED;
        java.util.Map<String, String> door = new java.util.LinkedHashMap<String, String>();
        door.put("door", "Driver");
        r.extras.add(new app.carrules.core.ExtraCondition(ConditionType.DOOR_IS_CLOSED, door));
        java.util.Map<String, String> window = new java.util.LinkedHashMap<String, String>();
        window.put("win", "All");
        r.extras.add(new app.carrules.core.ExtraCondition(ConditionType.WINDOW_IS_OPEN, window));

        Rule back = RuleJson.fromJson(new JSONObject(RuleJson.toJson(r).toString()));

        assertEquals(2, back.extras.size());
        assertEquals(ConditionType.DOOR_IS_CLOSED, back.extras.get(0).condition);
        assertEquals("Driver", back.extras.get(0).params.get("door"));
        assertEquals(ConditionType.WINDOW_IS_OPEN, back.extras.get(1).condition);
        assertEquals("All", back.extras.get(1).params.get("win"));
    }

    @Test
    public void aRuleSavedBeforeFurtherConditionsStillLoads() throws Exception {
        Rule r = Rule.create("Old");
        JSONObject json = RuleJson.toJson(r);
        assertTrue(!json.has("extras"));
        assertEquals(0, RuleJson.fromJson(json).extras.size());
    }
}
