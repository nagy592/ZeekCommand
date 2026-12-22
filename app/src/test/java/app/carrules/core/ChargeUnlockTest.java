package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ChargeUnlockTest {

    private static final class FakeCar implements ChargeUnlock.Car {
        Integer value;
        boolean ignoresWrites;
        final List<Integer> writes = new ArrayList<Integer>();

        FakeCar(Integer value) {
            this.value = value;
        }

        @Override
        public Integer read() {
            return value;
        }

        @Override
        public void write(int v) {
            writes.add(v);
            if (!ignoresWrites) value = v;
        }
    }

    private static final PassengerClimate.Pause NO_WAIT = new PassengerClimate.Pause() {
        @Override public void forTheCarToAct() {}
    };

    @Test
    public void switchesOffAndReadsBack() throws Exception {
        FakeCar car = new FakeCar(1);
        String result = ChargeUnlock.set(car, false, GearState.PARK, NO_WAIT);
        assertEquals("[0]", car.writes.toString());
        assertTrue(result, result.contains("now off"));
    }

    @Test
    public void switchesOn() throws Exception {
        FakeCar car = new FakeCar(0);
        ChargeUnlock.set(car, true, GearState.PARK, NO_WAIT);
        assertEquals("[1]", car.writes.toString());
    }

    @Test
    public void alreadyInThatStateSendsNothing() throws Exception {
        FakeCar car = new FakeCar(1);
        String result = ChargeUnlock.set(car, true, GearState.PARK, NO_WAIT);
        assertTrue(car.writes.isEmpty());
        assertTrue(result, result.contains("already on"));
    }

    @Test
    public void onlyInPark() {
        FakeCar car = new FakeCar(1);
        try {
            ChargeUnlock.set(car, false, GearState.DRIVE, NO_WAIT);
            fail();
        } catch (Exception expected) {
            assertTrue(car.writes.isEmpty());
        }
    }

    @Test
    public void doesNotWriteWhenTheCarGivesNoClearReading() {
        for (Integer odd : new Integer[] {null, 2, -1, 255}) {
            FakeCar car = new FakeCar(odd);
            try {
                ChargeUnlock.set(car, false, GearState.PARK, NO_WAIT);
                fail();
            } catch (Exception expected) {
                assertTrue(car.writes.isEmpty());
            }
        }
    }

    @Test
    public void failsLoudlyIfTheSettingDoesNotChange() {
        FakeCar car = new FakeCar(1);
        car.ignoresWrites = true;
        try {
            ChargeUnlock.set(car, false, GearState.PARK, NO_WAIT);
            fail();
        } catch (Exception expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("DID NOT CHANGE"));
        }
    }

    @Test
    public void readsTheWantedState() {
        assertEquals(Boolean.TRUE, ChargeUnlock.wanted("On"));
        assertEquals(Boolean.FALSE, ChargeUnlock.wanted(" off "));
        assertNull(ChargeUnlock.wanted("maybe"));
        assertNull(ChargeUnlock.wanted(null));
        assertEquals(Boolean.TRUE, ChargeUnlock.isOn(1));
        assertEquals(Boolean.FALSE, ChargeUnlock.isOn(0));
        assertNull(ChargeUnlock.isOn(2));
        assertNull(ChargeUnlock.isOn(null));
    }

    // ----- the engine -----

    private final List<Rule> rules = new ArrayList<Rule>();
    private Boolean autoUnlock = null;

    private final RuleEngine engine = new RuleEngine(
            () -> rules,
            rule -> "ok",
            new Ports.Signals() {
                @Override public boolean available() { return true; }
                @Override public Boolean isParked() { return true; }
                @Override public Boolean chargeAutoUnlock() { return autoUnlock; }
            },
            m -> {},
            () -> java.time.LocalDateTime.of(2026, 12, 18, 12, 0),
            (delay, task) -> task.run());

    @Test
    public void conditionPassesBlocksAndFailsSafe() {
        Rule r = Rule.create("c");
        r.trigger = TriggerType.SCREEN_ON;
        r.actionParams.put("message", "x");
        r.condition = ConditionType.CHARGE_UNLOCK_ON;
        rules.add(r);
        TriggerEvent e = TriggerEvent.of(TriggerType.SCREEN_ON);

        autoUnlock = null;
        assertEquals(0, engine.handle(e));
        autoUnlock = false;
        assertEquals(0, engine.handle(e));
        autoUnlock = true;
        assertEquals(1, engine.handle(e));
        r.condition = ConditionType.CHARGE_UNLOCK_OFF;
        assertEquals(0, engine.handle(e));
        autoUnlock = false;
        assertEquals(1, engine.handle(e));
    }

    @Test
    public void actionRuleIsValidWithItsDefault() {
        Rule r = Rule.create("a");
        r.trigger = TriggerType.CHARGING_FINISHED;
        r.action = ActionType.CHARGE_UNLOCK;
        r.actionParams.put("state", "Off");
        assertNull(RuleValidator.validate(r));
        assertTrue(ActionType.CHARGE_UNLOCK.needsCar());
        assertEquals(Menu.Then.LOCKS, Menu.Then.of(ActionType.CHARGE_UNLOCK));
    }
}
