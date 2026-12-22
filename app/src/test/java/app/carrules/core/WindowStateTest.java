package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class WindowStateTest {

    private static String names(List<TriggerEvent> events) {
        StringBuilder sb = new StringBuilder();
        for (TriggerEvent e : events) {
            if (sb.length() > 0) sb.append(",");
            sb.append(e.type.name()).append(":").append(e.value);
        }
        return sb.toString();
    }

    @Test
    public void firstReadingOnlySetsTheStartingPoint() {
        WindowTracker t = new WindowTracker();
        assertEquals("", names(t.update(100, 0, 0, 0)));
        assertEquals(Boolean.TRUE, t.isOpen(Windows.Window.DRIVER));
        assertEquals(Boolean.FALSE, t.isOpen(Windows.Window.PASSENGER));
        assertEquals(Boolean.TRUE, t.isOpen(Windows.Window.ALL));
    }

    @Test
    public void openingAndClosingGivesWindowAndAllEvents() {
        WindowTracker t = new WindowTracker();
        t.update(0, 0, 0, 0);
        assertEquals("WINDOW_OPENED:Driver,WINDOW_OPENED:All", names(t.update(30, 0, 0, 0)));
        // Moving further changes nothing: only open or closed matters.
        assertEquals("", names(t.update(100, 0, 0, 0)));
        assertEquals("WINDOW_OPENED:Rear L", names(t.update(100, 0, 40, 0)));
        assertEquals("WINDOW_CLOSED:Driver", names(t.update(0, 0, 40, 0)));
        assertEquals("WINDOW_CLOSED:Rear L,WINDOW_CLOSED:All", names(t.update(0, 0, 0, 0)));
    }

    @Test
    public void aWindowAtTwoPercentOrLessCountsAsClosed() {
        WindowTracker t = new WindowTracker();
        t.update(0, 0, 0, 0);
        assertEquals("", names(t.update(2, 0, 0, 0)));
        assertEquals(Boolean.FALSE, t.isOpen(Windows.Window.DRIVER));
        assertEquals("WINDOW_OPENED:Driver,WINDOW_OPENED:All", names(t.update(3, 0, 0, 0)));
    }

    @Test
    public void readingsThatAreNotPercentagesAreIgnored() {
        WindowTracker t = new WindowTracker();
        t.update(0, 0, 0, 0);
        // 1016 is what the car says for a window that does not exist.
        assertEquals("", names(t.update(1016, null, -1, 101)));
        assertEquals(Boolean.FALSE, t.isOpen(Windows.Window.DRIVER));
        assertEquals(Boolean.FALSE, t.isOpen(Windows.Window.ALL));
    }

    @Test
    public void allIsUnknownUntilEveryWindowHasBeenRead() {
        WindowTracker t = new WindowTracker();
        t.update(0, 0, null, null);
        assertNull(t.isOpen(Windows.Window.ALL));
        assertNull(t.isOpen(Windows.Window.REAR_RIGHT));
        t.update(40, 0, null, null);
        assertEquals(Boolean.TRUE, t.isOpen(Windows.Window.ALL));
        t.reset();
        assertNull(t.isOpen(Windows.Window.DRIVER));
    }

    // ----- the engine -----

    private final List<Rule> rules = new ArrayList<Rule>();
    private final List<String> ran = new ArrayList<String>();
    private final List<String> log = new ArrayList<String>();
    private Boolean windowOpen = null;
    private Boolean doorOpen = null;
    private Boolean parked = null;

    private final RuleEngine engine = new RuleEngine(
            () -> rules,
            rule -> {
                ran.add(rule.name);
                return "ok";
            },
            new Ports.Signals() {
                @Override public boolean available() { return true; }
                @Override public Boolean isParked() { return parked; }
                @Override public Boolean windowOpen(String window) { return windowOpen; }
                @Override public Boolean doorOpen(String door) { return doorOpen; }
            },
            log::add,
            () -> java.time.LocalDateTime.of(2026, 12, 18, 12, 0),
            (delay, task) -> task.run());

    private Rule screenRule(String name) {
        Rule r = Rule.create(name);
        r.trigger = TriggerType.SCREEN_ON;
        r.actionParams.put("message", "x");
        rules.add(r);
        return r;
    }

    @Test
    public void windowTriggerFiresOnlyForItsWindow() {
        Rule driver = Rule.create("driver");
        driver.trigger = TriggerType.WINDOW_OPENED;
        driver.triggerParams.put("win", "Driver");
        rules.add(driver);
        Rule all = Rule.create("all");
        all.trigger = TriggerType.WINDOW_CLOSED;
        all.triggerParams.put("win", "All");
        rules.add(all);

        assertEquals(0, engine.handle(TriggerEvent.window(TriggerType.WINDOW_OPENED, "Passenger")));
        assertEquals(1, engine.handle(TriggerEvent.window(TriggerType.WINDOW_OPENED, "Driver")));
        assertEquals(0, engine.handle(TriggerEvent.window(TriggerType.WINDOW_CLOSED, "Driver")));
        assertEquals(1, engine.handle(TriggerEvent.window(TriggerType.WINDOW_CLOSED, "All")));
        assertEquals("[driver, all]", ran.toString());
    }

    @Test
    public void windowConditionPassesBlocksAndFailsSafe() {
        Rule r = screenRule("only if window open");
        r.condition = ConditionType.WINDOW_IS_OPEN;
        r.conditionParams.put("win", "All");
        TriggerEvent e = TriggerEvent.of(TriggerType.SCREEN_ON);

        windowOpen = null;
        assertEquals(0, engine.handle(e));
        windowOpen = false;
        assertEquals(0, engine.handle(e));
        windowOpen = true;
        assertEquals(1, engine.handle(e));
        r.condition = ConditionType.WINDOW_IS_CLOSED;
        assertEquals(0, engine.handle(e));
        windowOpen = false;
        assertEquals(1, engine.handle(e));
    }

    // ----- further ONLY IFs -----

    @Test
    public void everyFurtherConditionMustPassToo() {
        Rule r = screenRule("both");
        r.condition = ConditionType.ONLY_IF_PARKED;
        r.extras.add(new ExtraCondition(ConditionType.DOOR_IS_CLOSED, mapOf("door", "Driver")));
        r.extras.add(new ExtraCondition(ConditionType.WINDOW_IS_OPEN, mapOf("win", "Driver")));
        TriggerEvent e = TriggerEvent.of(TriggerType.SCREEN_ON);

        parked = true;
        doorOpen = false;
        windowOpen = true;
        assertEquals(1, engine.handle(e));

        windowOpen = false;           // the last one fails
        assertEquals(0, engine.handle(e));
        assertTrue(log.toString(), log.get(log.size() - 1).contains("window is closed"));

        windowOpen = true;
        doorOpen = true;              // the middle one fails
        assertEquals(0, engine.handle(e));
        assertTrue(log.toString(), log.get(log.size() - 1).contains("door is open"));

        doorOpen = false;
        parked = false;               // the first one fails
        assertEquals(0, engine.handle(e));
        assertTrue(log.toString(), log.get(log.size() - 1).contains("not parked"));
    }

    @Test
    public void aFurtherConditionThatCannotBeReadBlocks() {
        Rule r = screenRule("unknown");
        r.extras.add(new ExtraCondition(ConditionType.DOOR_IS_CLOSED, mapOf("door", "All")));
        doorOpen = null;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void furtherConditionsAreValidated() {
        Rule r = Rule.create("ok");
        r.trigger = TriggerType.SCREEN_ON;
        r.actionParams.put("message", "hello");
        r.extras.add(new ExtraCondition(ConditionType.WINDOW_IS_OPEN, mapOf("win", "Rear L")));
        r.extras.add(new ExtraCondition(ConditionType.COOLDOWN, mapOf("minutes", "5")));
        assertNull(RuleValidator.validate(r));

        r.extras.add(new ExtraCondition(ConditionType.WINDOW_IS_OPEN, mapOf("win", "Roof")));
        assertTrue(RuleValidator.validate(r) != null);
        r.extras.remove(r.extras.size() - 1);
        r.extras.add(new ExtraCondition(ConditionType.COOLDOWN, mapOf("minutes", "0")));
        assertTrue(RuleValidator.validate(r) != null);
        r.extras.remove(r.extras.size() - 1);
        r.extras.add(new ExtraCondition(ConditionType.ALWAYS, null));
        assertTrue(RuleValidator.validate(r) != null);
    }

    private static java.util.Map<String, String> mapOf(String k, String v) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<String, String>();
        m.put(k, v);
        return m;
    }
}
