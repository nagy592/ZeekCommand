package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class SpeedTest {
    @Test
    public void aboveWaitsUntilTheResetLimit() {
        Speed.Latch latch = new Speed.Latch();
        float reset = Speed.resetAt(true, 90, "");
        assertEquals(63f, reset, 0.01f);
        assertFalse(latch.fire("r", true, 90, false, reset, 0f));
        assertTrue(latch.fire("r", true, 90, false, reset, 91f));
        assertFalse(latch.fire("r", true, 90, false, reset, 80f));
        assertFalse(latch.fire("r", true, 90, false, reset, 95f));
        assertFalse(latch.fire("r", true, 90, false, reset, 64f));
        assertFalse(latch.fire("r", true, 90, false, reset, 92f));
        assertFalse(latch.fire("r", true, 90, false, reset, 63f));
        assertTrue(latch.fire("r", true, 90, false, reset, 92f));
    }

    @Test
    public void belowNeverFiresAtAStandstillStartAndResetsAbove() {
        Speed.Latch latch = new Speed.Latch();
        float reset = Speed.resetAt(false, 50, null);
        assertEquals(75f, reset, 0.01f);
        assertFalse(latch.fire("r", false, 50, false, reset, 0f));
        assertFalse(latch.fire("r", false, 50, false, reset, 60f));
        assertFalse(latch.fire("r", false, 50, false, reset, 40f));
        assertFalse(latch.fire("r", false, 50, false, reset, 76f));
        assertTrue(latch.fire("r", false, 50, false, reset, 48f));
        assertFalse(latch.fire("r", false, 50, false, reset, 60f));
        assertFalse(latch.fire("r", false, 50, false, reset, 40f));
    }

    @Test
    public void oncePerJourneyWaitsForTheCarToBeLocked() {
        Speed.Latch latch = new Speed.Latch();
        assertTrue(latch.fire("r", true, 90, true, 63f, 95f));
        assertFalse(latch.fire("r", true, 90, true, 63f, 10f));
        assertFalse(latch.fire("r", true, 90, true, 63f, 95f));
        assertFalse(latch.fire("d", false, 30, true, 45f, 0f));
        assertFalse(latch.fire("d", false, 30, true, 45f, 33f));
        assertTrue(latch.fire("d", false, 30, true, 45f, 20f));
        assertFalse(latch.fire("d", false, 30, true, 45f, 50f));
        assertFalse(latch.fire("d", false, 30, true, 45f, 20f));
        latch.newJourney();
        assertTrue(latch.fire("r", true, 90, true, 63f, 95f));
        assertFalse(latch.fire("d", false, 30, true, 45f, 0f));
    }

    @Test
    public void resetLimitMustStayOnItsSide() {
        assertEquals(63, Speed.defaultReset(true, 90));
        assertEquals(75, Speed.defaultReset(false, 50));
        assertEquals(53, Speed.defaultReset(false, 35));
        assertTrue(Speed.resetAllowed(true, 90, 50));
        assertTrue(Speed.resetAllowed(true, 90, 63));
        assertFalse(Speed.resetAllowed(true, 90, 64));
        assertTrue(Speed.resetAllowed(false, 50, 75));
        assertFalse(Speed.resetAllowed(false, 50, 74));
        assertEquals(50f, Speed.resetAt(true, 90, "50"), 0.01f);
        assertEquals(63f, Speed.resetAt(true, 90, "80"), 0.01f);
        assertEquals(100f, Speed.resetAt(false, 50, "100"), 0.01f);
        assertEquals(75f, Speed.resetAt(false, 50, "60"), 0.01f);
    }

    @Test
    public void validatorRefusesAResetLimitOnTheWrongSide() {
        Rule fast = Rule.create("fast");
        fast.trigger = TriggerType.SPEED_ABOVE;
        fast.triggerParams.put("kmh", "90");
        fast.triggerParams.put("again", Speed.RESET);
        fast.triggerParams.put(Speed.RESET_BELOW, "70");
        fast.action = ActionType.NOTIFY;
        fast.actionParams.put("title", "x");
        fast.actionParams.put("text", "y");
        String error = RuleValidator.validate(fast);
        assertTrue(error, error != null && error.contains("63 km/h or less"));
        fast.triggerParams.put(Speed.RESET_BELOW, "60");
        String ok = RuleValidator.validate(fast);
        assertTrue(String.valueOf(ok), ok == null || !ok.contains("Reset limit"));
    }

    @Test
    public void engineFiresSpeedRuleAndResetsTheJourneyOnLock() {
        final List<Rule> rules = new ArrayList<Rule>();
        final float[] speed = {0f};
        RuleEngine engine = new RuleEngine(() -> rules, r -> "ok", new Ports.Signals() {
            @Override public boolean available() { return true; }
            @Override public Boolean isParked() { return true; }
            @Override public Float speed() { return speed[0]; }
        }, line -> { }, () -> LocalDateTime.of(2026, 12, 31, 12, 0), (d, task) -> task.run());
        Rule fast = Rule.create("fast");
        fast.trigger = TriggerType.SPEED_ABOVE;
        fast.triggerParams.put("kmh", "90");
        fast.triggerParams.put("again", Speed.JOURNEY);
        rules.add(fast);
        assertEquals(0, engine.handle(TriggerEvent.speed(TriggerType.SPEED_ABOVE, 50f)));
        assertEquals(1, engine.handle(TriggerEvent.speed(TriggerType.SPEED_ABOVE, 91f)));
        assertEquals(0, engine.handle(TriggerEvent.speed(TriggerType.SPEED_ABOVE, 20f)));
        assertEquals(0, engine.handle(TriggerEvent.speed(TriggerType.SPEED_ABOVE, 95f)));
        engine.handle(TriggerEvent.of(TriggerType.CAR_LOCKED));
        assertEquals(1, engine.handle(TriggerEvent.speed(TriggerType.SPEED_ABOVE, 95f)));

        Rule slow = Rule.create("slow");
        slow.trigger = TriggerType.SCREEN_ON;
        slow.condition = ConditionType.SPEED;
        slow.conditionParams.put("is", "Below");
        slow.conditionParams.put("kmh", "10");
        rules.clear();
        rules.add(slow);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        speed[0] = 40f;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }
}
