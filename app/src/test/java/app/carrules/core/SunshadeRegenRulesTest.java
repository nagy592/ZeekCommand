package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class SunshadeRegenRulesTest {
    private static final PassengerClimate.Pause NO_WAIT = () -> { };

    @Test
    public void sunshadePercentMapsToTheCarsScale() {
        assertEquals(1, Sunshade.position(0));
        assertEquals(26, Sunshade.position(100));
        assertEquals(14, Sunshade.position(50));
        assertEquals(0, Sunshade.percent(1));
        assertEquals(100, Sunshade.percent(26));
        assertEquals(Boolean.FALSE, Sunshade.isOpen(1));
        assertEquals(Boolean.FALSE, Sunshade.isOpen(2));
        assertEquals(Boolean.TRUE, Sunshade.isOpen(13));
        assertNull(Sunshade.isOpen(255));
        assertNull(Sunshade.isOpen(null));
    }

    @Test
    public void sunshadeTrackerReportsOpenedAndClosedOnce() {
        Sunshade.Tracker t = new Sunshade.Tracker();
        assertTrue(t.update(1).isEmpty());
        assertEquals(Boolean.FALSE, t.isOpen());
        assertTrue(t.update(255).isEmpty());
        List<TriggerEvent> opened = t.update(4);
        assertEquals(1, opened.size());
        assertEquals(TriggerType.SUNSHADE_OPENED, opened.get(0).type);
        assertTrue(t.update(20).isEmpty());
        assertEquals(TriggerType.SUNSHADE_CLOSED, t.update(1).get(0).type);
    }

    @Test
    public void sunshadeMovesOnlyInParkAndWaitsUntilThere() throws Exception {
        final int[] pos = {1};
        Sunshade.Car car = new Sunshade.Car() {
            int target = 1;

            @Override
            public Integer read() {
                if (pos[0] < target) pos[0] = Math.min(target, pos[0] + 5);
                if (pos[0] > target) pos[0] = Math.max(target, pos[0] - 5);
                return pos[0];
            }

            @Override
            public void write(int position) {
                target = position;
            }
        };
        try {
            Sunshade.set(car, 100, GearState.DRIVE, NO_WAIT);
            fail("moved outside P");
        } catch (IllegalStateException expected) {
            assertEquals(1, pos[0]);
        }
        assertTrue(Sunshade.set(car, 100, GearState.PARK, NO_WAIT).startsWith("sunshade now fully open"));
        assertEquals(26, pos[0]);
        assertTrue(Sunshade.set(car, 100, GearState.PARK, NO_WAIT).startsWith("sunshade already"));
    }

    private static final class FakeDrive implements DriveSetting.Car {
        int regen = DriveSetting.REGEN_STRONG;
        int pedal = 1;
        boolean onlyZoned;
        int writes;

        @Override
        public Integer read(int function) {
            return function == DriveSetting.REGEN ? regen : pedal;
        }

        @Override
        public void write(int function, int value) {
            writes++;
            if (!onlyZoned) store(function, value);
        }

        @Override
        public void writeZoned(int function, int zone, int value) {
            writes++;
            assertEquals(DriveSetting.WHOLE_CAR_ZONE, zone);
            store(function, value);
        }

        private void store(int function, int value) {
            if (function == DriveSetting.REGEN) regen = value; else pedal = value;
        }
    }

    @Test
    public void regenAndOnePedalChangeInParkAndFallBackToTheZone() throws Exception {
        FakeDrive car = new FakeDrive();
        assertTrue(DriveSetting.setRegen(car, "Standard", GearState.PARK, NO_WAIT).contains("now Standard"));
        assertEquals(DriveSetting.REGEN_STANDARD, car.regen);
        assertEquals(1, car.writes);
        car.onlyZoned = true;
        assertTrue(DriveSetting.setRegen(car, "Strong", GearState.PARK, NO_WAIT).contains("now Strong"));
        assertEquals(3, car.writes);
        assertTrue(DriveSetting.setOnePedal(car, "Off", GearState.PARK, NO_WAIT).contains("now off"));
        assertEquals(0, car.pedal);
        car.pedal = 1;
        assertTrue(DriveSetting.setAwayLock(car, "Off", GearState.PARK, NO_WAIT).contains("walk-away lock now off"));
        car.pedal = 2;
        assertTrue(DriveSetting.setBlindWithWindows(car, "On", GearState.PARK, NO_WAIT).contains("now on"));
        assertEquals(1, car.pedal);
        assertTrue(DriveSetting.setBlindWithWindows(car, "Off", GearState.PARK, NO_WAIT).contains("now off"));
        assertEquals(2, car.pedal);
        car.pedal = 0;
        assertEquals(Boolean.TRUE, DriveSetting.onOff(1));
        assertNull(DriveSetting.onOff(255));
        try {
            DriveSetting.setOnePedal(car, "On", GearState.DRIVE, NO_WAIT);
            fail("changed outside P");
        } catch (IllegalStateException expected) {
            assertEquals(0, car.pedal);
        }
    }

    @Test
    public void ruleStateConditionAndRuleActionValidate() {
        final List<Rule> rules = new ArrayList<Rule>();
        final List<String> ran = new ArrayList<String>();
        RuleEngine engine = new RuleEngine(() -> rules, r -> {
            ran.add(r.name);
            return "ok";
        }, new Ports.Signals() {
            @Override public boolean available() { return true; }
            @Override public Boolean isParked() { return true; }
        }, line -> { }, () -> LocalDateTime.of(2026, 12, 25, 12, 0), (d, task) -> task.run());

        Rule other = Rule.create("other");
        other.trigger = TriggerType.TIME_OF_DAY;
        other.enabled = false;
        rules.add(other);
        Rule check = Rule.create("check");
        check.trigger = TriggerType.SCREEN_ON;
        check.condition = ConditionType.RULE_STATE;
        check.conditionParams.put("rule", other.id);
        check.conditionParams.put("state", "On");
        rules.add(check);

        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        other.enabled = true;
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        check.conditionParams.put("rule", "gone");
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));

        Rule sw = Rule.create("switch");
        sw.action = ActionType.RULE_SWITCH;
        sw.actionParams.put("state", "Off");
        assertNotNull(RuleValidator.validate(sw));
        sw.actionParams.put("rules", other.id + "," + check.id);
        assertNull(RuleValidator.validate(sw));
        assertFalse(ActionType.RULE_SWITCH.needsCar());
        assertTrue(ActionType.REGEN.needsCar());
    }
}
