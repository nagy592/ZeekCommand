package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class RuleEngineTest {

    private final List<Rule> rules = new ArrayList<Rule>();
    private final List<String> ran = new ArrayList<String>();
    private final List<String> logLines = new ArrayList<String>();
    private final List<Long> delays = new ArrayList<Long>();
    private LocalDateTime now = LocalDateTime.of(2026, 12, 15, 12, 0);
    private Boolean parked = null;
    private boolean runnerFails = false;

    private final RuleEngine engine = new RuleEngine(
            () -> rules,
            rule -> {
                if (runnerFails) throw new IllegalStateException("boom");
                ran.add(rule.name);
                return "ok";
            },
            new Ports.Signals() {
                @Override public boolean available() { return parked != null; }
                @Override public Boolean isParked() { return parked; }
            },
            logLines::add,
            () -> now,
            (delay, task) -> {
                delays.add(delay);
                task.run();
            });

    private Rule rule(String name, TriggerType trigger) {
        Rule r = Rule.create(name);
        r.trigger = trigger;
        rules.add(r);
        return r;
    }

    @Test
    public void firesRuleWhenTriggerMatches() {
        rule("screen", TriggerType.SCREEN_ON);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        assertEquals(1, ran.size());
        assertEquals("screen", ran.get(0));
    }

    @Test
    public void ignoresOtherTriggersAndDisabledRules() {
        rule("screen", TriggerType.SCREEN_ON);
        Rule off = rule("disabled", TriggerType.POWER_CONNECTED);
        off.enabled = false;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.POWER_CONNECTED)));
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.NETWORK_CONNECTED)));
        assertTrue(ran.isEmpty());
    }

    @Test
    public void timeTriggerFiresOnlyAtItsMinuteAndOnlyOnce() {
        Rule r = rule("morning", TriggerType.TIME_OF_DAY);
        r.triggerParams.put("time", "07:30");

        assertEquals(0, engine.handle(TriggerEvent.time(LocalDateTime.of(2026, 12, 15, 7, 29))));
        assertEquals(1, engine.handle(TriggerEvent.time(LocalDateTime.of(2026, 12, 15, 7, 30))));
        assertEquals(0, engine.handle(TriggerEvent.time(LocalDateTime.of(2026, 12, 15, 7, 30))));
        assertEquals(1, engine.handle(TriggerEvent.time(LocalDateTime.of(2026, 12, 16, 7, 30))));
        assertEquals(2, ran.size());
    }

    @Test
    public void timeWindowBlocksOutsideAndAllowsInside() {
        Rule r = rule("windowed", TriggerType.SCREEN_ON);
        r.condition = ConditionType.TIME_WINDOW;
        r.conditionParams.put("start", "08:00");
        r.conditionParams.put("end", "18:00");

        now = LocalDateTime.of(2026, 12, 15, 7, 59);
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        now = LocalDateTime.of(2026, 12, 15, 8, 0);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        now = LocalDateTime.of(2026, 12, 15, 18, 0);
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void timeWindowCanWrapPastMidnight() {
        Rule r = rule("night", TriggerType.SCREEN_ON);
        r.condition = ConditionType.TIME_WINDOW;
        r.conditionParams.put("start", "22:00");
        r.conditionParams.put("end", "06:00");

        now = LocalDateTime.of(2026, 12, 15, 23, 30);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        now = LocalDateTime.of(2026, 12, 16, 5, 59);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        now = LocalDateTime.of(2026, 12, 16, 12, 0);
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void parkedConditionFailsSafeWhenUnknownOrNotParked() {
        Rule r = rule("parked only", TriggerType.SCREEN_ON);
        r.condition = ConditionType.ONLY_IF_PARKED;

        parked = null;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        parked = Boolean.FALSE;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        parked = Boolean.TRUE;
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void cooldownBlocksRepeatsUntilTimePasses() {
        Rule r = rule("cool", TriggerType.SCREEN_ON);
        r.condition = ConditionType.COOLDOWN;
        r.conditionParams.put("minutes", "10");

        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        now = now.plusMinutes(5);
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        now = now.plusMinutes(6);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void delayIsPassedToTheScheduler() {
        Rule r = rule("later", TriggerType.SCREEN_ON);
        r.delaySeconds = 30;
        engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON));
        assertEquals(1, delays.size());
        assertEquals(30000L, (long) delays.get(0));
    }

    @Test
    public void failingActionIsLoggedAndDoesNotThrow() {
        rule("broken", TriggerType.SCREEN_ON);
        runnerFails = true;
        engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON));
        assertTrue(ran.isEmpty());
        assertTrue(logLines.get(logLines.size() - 1).contains("FAILED"));
        assertTrue(logLines.get(logLines.size() - 1).contains("boom"));
    }

    @Test
    public void runNowIgnoresTriggerAndCondition() {
        Rule r = rule("manual", TriggerType.SCREEN_ON);
        r.condition = ConditionType.ONLY_IF_PARKED;
        parked = Boolean.FALSE;
        engine.runNow(r);
        assertEquals(1, ran.size());
    }
}
