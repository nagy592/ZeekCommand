package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class TemperatureTest {
    @Test
    public void firesOnceUntilItDropsADegreeBack() {
        Temperature.Latch latch = new Temperature.Latch();
        assertFalse(latch.fire("r", true, 35, 30f));
        assertTrue(latch.fire("r", true, 35, 35.2f));
        assertFalse(latch.fire("r", true, 35, 34.9f));
        assertFalse(latch.fire("r", true, 35, 35.3f));
        assertFalse(latch.fire("r", true, 35, 33.9f));
        assertTrue(latch.fire("r", true, 35, 36f));
        assertTrue(latch.fire("cold", false, 15, 12f));
        assertFalse(latch.fire("cold", false, 15, 11f));
    }

    @Test
    public void engineMatchesPlaceAndNumber() {
        final List<Rule> rules = new ArrayList<Rule>();
        final List<String> ran = new ArrayList<String>();
        RuleEngine engine = new RuleEngine(() -> rules, r -> {
            ran.add(r.name);
            return "ok";
        }, new Ports.Signals() {
            @Override public boolean available() { return true; }
            @Override public Boolean isParked() { return true; }
        }, line -> { }, () -> LocalDateTime.of(2026, 12, 25, 12, 0), (d, task) -> task.run());
        Rule hot = Rule.create("hot");
        hot.trigger = TriggerType.TEMP_ABOVE;
        hot.triggerParams.put("where", "Cabin");
        hot.triggerParams.put("degrees", "35");
        rules.add(hot);
        assertEquals(0, engine.handle(TriggerEvent.temperature(TriggerType.TEMP_ABOVE, "Outside", 40f)));
        assertEquals(0, engine.handle(TriggerEvent.temperature(TriggerType.TEMP_ABOVE, "Cabin", 30f)));
        assertEquals(1, engine.handle(TriggerEvent.temperature(TriggerType.TEMP_ABOVE, "Cabin", 36.5f)));
        assertEquals(0, engine.handle(TriggerEvent.temperature(TriggerType.TEMP_ABOVE, "Cabin", 37f)));
        assertEquals(0, engine.handle(TriggerEvent.temperature(TriggerType.TEMP_BELOW, "Cabin", 20f)));
        assertEquals(Float.valueOf(36.5f), Temperature.reading(Temperature.eventValue("Cabin", 36.5f)));
    }

    @Test
    public void conditionChecksTheLatestReading() {
        final List<Rule> rules = new ArrayList<Rule>();
        final float[] cabin = {28f};
        RuleEngine engine = new RuleEngine(() -> rules, r -> "ok", new Ports.Signals() {
            @Override public boolean available() { return true; }
            @Override public Boolean isParked() { return true; }
            @Override public Float temperature(String where) { return "Cabin".equals(where) ? cabin[0] : null; }
        }, line -> { }, () -> LocalDateTime.of(2026, 12, 25, 12, 0), (d, task) -> task.run());
        Rule r = Rule.create("hot");
        r.trigger = TriggerType.SCREEN_ON;
        r.condition = ConditionType.TEMPERATURE;
        r.conditionParams.put("is", "Above");
        r.conditionParams.put("where", "Cabin");
        r.conditionParams.put("degrees", "30");
        rules.add(r);
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        cabin[0] = 31.5f;
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        r.conditionParams.put("where", "Outside");
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void oldSeparateConditionsAreReadAsTheMergedOnes() {
        java.util.Map<String, String> p = new java.util.HashMap<String, String>();
        assertEquals(ConditionType.SUNSHADE, ConditionType.fromStored("sunshade_open", p));
        assertEquals("Open", p.get("state"));
        p.clear();
        assertEquals(ConditionType.TEMPERATURE, ConditionType.fromStored("temp_below", p));
        assertEquals("Below", p.get("is"));
        p.clear();
        assertEquals(ConditionType.SENTRY, ConditionType.fromStored("sentry_off", p));
        assertEquals("Off", p.get("state"));
        assertEquals(ConditionType.RULE_STATE, ConditionType.fromStored("rule_state", p));
    }
}
