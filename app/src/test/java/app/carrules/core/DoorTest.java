package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class DoorTest {

    private static String names(List<TriggerEvent> events) {
        StringBuilder sb = new StringBuilder();
        for (TriggerEvent e : events) {
            if (sb.length() > 0) sb.append(",");
            sb.append(e.type.name()).append(e.value == null ? "" : ":" + e.value);
        }
        return sb.toString();
    }

    @Test
    public void firstReadingOnlySetsTheStartingPoint() {
        DoorTracker t = new DoorTracker();
        assertEquals("", names(t.update(0, 0, 1, 0, 1)));
        assertEquals(Boolean.TRUE, t.isOpen(DoorTracker.Door.REAR_RIGHT));
        assertEquals(Boolean.TRUE, t.isOpen(DoorTracker.Door.ALL));
        assertEquals(Boolean.TRUE, t.isLocked());
    }

    @Test
    public void openingAndClosingOneDoorGivesDoorAndAllEvents() {
        DoorTracker t = new DoorTracker();
        t.update(0, 0, 0, 0, 0);
        assertEquals("DOOR_OPENED:Driver,DOOR_OPENED:All", names(t.update(1, 0, 0, 0, 0)));
        assertEquals("DOOR_OPENED:Passenger", names(t.update(1, 1, 0, 0, 0)));
        assertEquals("DOOR_CLOSED:Driver", names(t.update(0, 1, 0, 0, 0)));
        assertEquals("DOOR_CLOSED:Passenger,DOOR_CLOSED:All", names(t.update(0, 0, 0, 0, 0)));
    }

    @Test
    public void doorZonesAreRearRightDriverSide() {
        assertEquals(0x1, DoorTracker.Door.DRIVER.zone);
        assertEquals(0x4, DoorTracker.Door.PASSENGER.zone);
        assertEquals(0x40, DoorTracker.Door.REAR_RIGHT.zone);
        assertEquals(0x10, DoorTracker.Door.REAR_LEFT.zone);
    }

    @Test
    public void oddReadingsAreIgnoredAndKeepTheOldState() {
        DoorTracker t = new DoorTracker();
        t.update(0, 0, 0, 0, 0);
        // The car once answered 0x21020101 for a rear door while locking, and -1 means no such zone.
        assertEquals("", names(t.update(0, 0, 0x21020101, -1, null)));
        assertEquals(Boolean.FALSE, t.isOpen(DoorTracker.Door.REAR_RIGHT));
        assertEquals(Boolean.FALSE, t.isOpen(DoorTracker.Door.ALL));
    }

    @Test
    public void allIsUnknownUntilEveryDoorHasBeenRead() {
        DoorTracker t = new DoorTracker();
        t.update(0, 0, null, null, null);
        assertNull(t.isOpen(DoorTracker.Door.ALL));
        assertEquals(Boolean.FALSE, t.isOpen(DoorTracker.Door.DRIVER));
        assertNull(t.isOpen(DoorTracker.Door.REAR_LEFT));
        // One open door is enough to know "a door is open".
        t.update(1, 0, null, null, null);
        assertEquals(Boolean.TRUE, t.isOpen(DoorTracker.Door.ALL));
    }

    @Test
    public void lockAndUnlockEvents() {
        DoorTracker t = new DoorTracker();
        t.update(0, 0, 0, 0, 0);
        assertEquals("CAR_LOCKED", names(t.update(0, 0, 0, 0, 1)));
        assertEquals("", names(t.update(0, 0, 0, 0, 1)));
        assertEquals("CAR_UNLOCKED", names(t.update(0, 0, 0, 0, 0)));
        assertEquals(Boolean.FALSE, t.isLocked());
    }

    @Test
    public void doorNamesAreFoundWhateverTheCase() {
        assertEquals(DoorTracker.Door.REAR_LEFT, DoorTracker.Door.from("rear left"));
        assertEquals(DoorTracker.Door.ALL, DoorTracker.Door.from(" All "));
        assertNull(DoorTracker.Door.from("boot"));
    }

    // ----- the engine -----

    private final List<Rule> rules = new ArrayList<Rule>();
    private final List<String> ran = new ArrayList<String>();
    private final List<String> log = new ArrayList<String>();
    private Boolean driverOpen = null;
    private Boolean carLocked = null;

    private final RuleEngine engine = new RuleEngine(
            () -> rules,
            rule -> {
                ran.add(rule.name);
                return "ok";
            },
            new Ports.Signals() {
                @Override public boolean available() { return driverOpen != null; }
                @Override public Boolean isParked() { return true; }
                @Override public Boolean doorOpen(String door) { return driverOpen; }
                @Override public Boolean locked() { return carLocked; }
            },
            log::add,
            () -> java.time.LocalDateTime.of(2026, 12, 18, 12, 0),
            (delay, task) -> task.run());

    private Rule doorRule(String name, TriggerType trigger, String door) {
        Rule r = Rule.create(name);
        r.trigger = trigger;
        r.triggerParams.put("door", door);
        rules.add(r);
        return r;
    }

    @Test
    public void doorTriggerMatching() {
        doorRule("driver", TriggerType.DOOR_OPENED, "Driver");
        doorRule("all", TriggerType.DOOR_OPENED, "All");
        assertEquals(0, engine.handle(TriggerEvent.door(TriggerType.DOOR_OPENED, "Passenger")));
        assertEquals(1, engine.handle(TriggerEvent.door(TriggerType.DOOR_OPENED, "Driver")));
        assertEquals("driver", ran.get(0));
        assertEquals(1, engine.handle(TriggerEvent.door(TriggerType.DOOR_OPENED, "All")));
        assertEquals("all", ran.get(1));
        assertEquals(0, engine.handle(TriggerEvent.door(TriggerType.DOOR_CLOSED, "Driver")));
    }

    @Test
    public void doorConditionPassesBlocksAndFailsSafe() {
        Rule r = Rule.create("only if open");
        r.trigger = TriggerType.SCREEN_ON;
        r.condition = ConditionType.DOOR_IS_OPEN;
        r.conditionParams.put("door", "Driver");
        rules.add(r);
        TriggerEvent e = TriggerEvent.of(TriggerType.SCREEN_ON);

        driverOpen = null;
        assertEquals(0, engine.handle(e));
        driverOpen = false;
        assertEquals(0, engine.handle(e));
        driverOpen = true;
        assertEquals(1, engine.handle(e));

        r.condition = ConditionType.DOOR_IS_CLOSED;
        assertEquals(0, engine.handle(e));
        driverOpen = false;
        assertEquals(1, engine.handle(e));
    }

    @Test
    public void lockConditions() {
        Rule r = Rule.create("only if locked");
        r.trigger = TriggerType.SCREEN_ON;
        r.condition = ConditionType.CAR_IS_LOCKED;
        rules.add(r);
        TriggerEvent e = TriggerEvent.of(TriggerType.SCREEN_ON);

        carLocked = null;
        assertEquals(0, engine.handle(e));
        carLocked = false;
        assertEquals(0, engine.handle(e));
        carLocked = true;
        assertEquals(1, engine.handle(e));
        r.condition = ConditionType.CAR_IS_UNLOCKED;
        assertEquals(0, engine.handle(e));
        carLocked = false;
        assertEquals(1, engine.handle(e));
    }

    @Test
    public void doorRulesAreValid() {
        Rule r = doorRule("ok", TriggerType.DOOR_CLOSED, "Rear left");
        r.actionParams.put("message", "hello");
        r.condition = ConditionType.DOOR_IS_OPEN;
        r.conditionParams.put("door", "All");
        assertNull(RuleValidator.validate(r));
        r.triggerParams.put("door", "Boot");
        assertTrue(RuleValidator.validate(r) != null);
    }
}
