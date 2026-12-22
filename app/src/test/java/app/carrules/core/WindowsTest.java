package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class WindowsTest {

    /** A pretend car: windows move 40% per pause, unless stuck. */
    private static final class FakeCar implements Windows.Car {
        final Map<Integer, Integer> position = new HashMap<Integer, Integer>();
        final Map<Integer, Integer> target = new HashMap<Integer, Integer>();
        final List<String> writes = new ArrayList<String>();
        boolean stuck;

        FakeCar() {
            position.put(0x10, 0);
            position.put(0x20, 0);
            position.put(0x100, 0);
            position.put(0x200, 0);
        }

        @Override
        public Integer read(int zone) {
            return position.get(zone);
        }

        @Override
        public void write(int zone, int percent) {
            writes.add(Integer.toHexString(zone) + "=" + percent);
            target.put(zone, percent);
        }

        void step() {
            if (stuck) return;
            for (Map.Entry<Integer, Integer> t : target.entrySet()) {
                int now = position.get(t.getKey());
                int to = t.getValue();
                position.put(t.getKey(), now < to ? Math.min(to, now + 40) : Math.max(to, now - 40));
            }
        }
    }

    private static PassengerClimate.Pause pauseFor(final FakeCar car) {
        return new PassengerClimate.Pause() {
            @Override public void forTheCarToAct() { car.step(); }
        };
    }

    @Test
    public void closesTheDriverWindow() throws Exception {
        FakeCar car = new FakeCar();
        car.position.put(0x10, 100);
        String text = Windows.set(car, "Driver", 0, GearState.PARK, pauseFor(car));
        assertEquals("driver window now 0% (was 100%)", text);
        assertEquals("[10=0]", car.writes.toString());
    }

    @Test
    public void allMovesOnlyTheWindowsThatNeedIt() throws Exception {
        FakeCar car = new FakeCar();
        car.position.put(0x20, 100);
        car.position.put(0x200, 50);
        String text = Windows.set(car, "All", 0, GearState.PARK, pauseFor(car));
        assertEquals("[20=0, 200=0]", car.writes.toString());
        assertTrue(text, text.contains("passenger window now 0% (was 100%)"));
        assertTrue(text, text.contains("rear r window now 0% (was 34%)"));
    }

    @Test
    public void alreadyThereWritesNothing() throws Exception {
        FakeCar car = new FakeCar();
        String text = Windows.set(car, "All", 0, GearState.PARK, pauseFor(car));
        assertEquals("already all windows at 0% open", text);
        assertTrue(car.writes.isEmpty());
    }

    @Test
    public void onlyInPark() {
        FakeCar car = new FakeCar();
        car.position.put(0x10, 100);
        for (GearState gear : new GearState[] {GearState.DRIVE, GearState.REVERSE, GearState.UNKNOWN}) {
            try {
                Windows.set(car, "Driver", 0, gear, pauseFor(car));
                fail("should refuse in " + gear);
            } catch (Exception expected) {
                assertTrue(expected.getMessage(), expected.getMessage().startsWith("Not sent"));
            }
        }
        assertTrue(car.writes.isEmpty());
    }

    @Test
    public void unreadableWindowBlocksEverything() {
        FakeCar car = new FakeCar();
        car.position.remove(0x100);
        try {
            Windows.set(car, "All", 0, GearState.PARK, pauseFor(car));
            fail();
        } catch (Exception expected) {
            assertTrue(expected.getMessage(), expected.getMessage().startsWith("Not sent"));
        }
        assertTrue(car.writes.isEmpty());
    }

    @Test
    public void reportsAWindowThatDidNotMove() {
        FakeCar car = new FakeCar();
        car.position.put(0x10, 100);
        car.stuck = true;
        try {
            Windows.set(car, "Driver", 0, GearState.PARK, pauseFor(car));
            fail();
        } catch (Exception expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("DID NOT REACH 0%"));
            assertTrue(expected.getMessage(), expected.getMessage().contains("driver window 100%"));
        }
    }

    @Test
    public void partialOpeningAndBadInput() throws Exception {
        FakeCar car = new FakeCar();
        assertEquals("rear l window now 30% (was 0%)",
                Windows.set(car, "rear l", 30, GearState.PARK, pauseFor(car)));
        for (int bad : new int[] {-1, 101}) {
            try {
                Windows.set(car, "Driver", bad, GearState.PARK, pauseFor(car));
                fail();
            } catch (Exception expected) {
                assertTrue(expected.getMessage().startsWith("Not sent"));
            }
        }
        try {
            Windows.set(car, "Sunroof", 0, GearState.PARK, pauseFor(car));
            fail();
        } catch (Exception expected) {
            assertTrue(expected.getMessage().startsWith("Not sent"));
        }
    }

    @Test
    public void rearWindowsAreSentTheNumberThatMatchesTheFrontHeight() throws Exception {
        FakeCar car = new FakeCar();
        String text = Windows.set(car, "All", 50, GearState.PARK, pauseFor(car));
        // Measured on the car: rear 100% is level with front 67%, so front 50% needs rear 75%.
        assertEquals("[10=50, 20=50, 100=75, 200=75]", car.writes.toString());
        assertTrue(text, text.contains("rear l window now 50% (was 0%)"));
        assertEquals(32, Windows.Window.DRIVER.height(32));
        assertEquals(67, Windows.Window.REAR_LEFT.height(100));
        assertEquals(48, Windows.Window.REAR_RIGHT.send(32));
        assertEquals(100, Windows.Window.REAR_RIGHT.send(100));
        assertEquals(100, Windows.Window.REAR_RIGHT.send(80));
        assertEquals(0, Windows.Window.REAR_RIGHT.send(0));
    }

    @Test
    public void rearAlreadyLevelWritesNothing() throws Exception {
        FakeCar car = new FakeCar();
        car.position.put(0x100, 75);
        car.position.put(0x10, 50);
        assertEquals("already driver window at 50% open",
                Windows.set(car, "Driver", 50, GearState.PARK, pauseFor(car)));
        assertEquals("already rear l window at 50% open",
                Windows.set(car, "Rear L", 50, GearState.PARK, pauseFor(car)));
        assertTrue(car.writes.isEmpty());
    }

    @Test
    public void zonesAndValidity() {
        assertEquals(0x10, Windows.Window.DRIVER.zone);
        assertEquals(0x20, Windows.Window.PASSENGER.zone);
        assertEquals(0x100, Windows.Window.REAR_LEFT.zone);
        assertEquals(0x200, Windows.Window.REAR_RIGHT.zone);
        assertEquals(4, Windows.Window.ALL.targets().length);
        assertNull(Windows.Window.from("boot"));
        assertTrue(Windows.valid(0) && Windows.valid(100));
        assertTrue(!Windows.valid(1016) && !Windows.valid(null) && !Windows.valid(-1));
    }

    @Test
    public void windowRuleIsValid() {
        Rule r = Rule.create("close");
        r.trigger = TriggerType.CAR_LOCKED;
        r.action = ActionType.WINDOWS;
        r.actionParams.put("window", "All");
        r.actionParams.put("percent", "0");
        assertNull(RuleValidator.validate(r));
        r.actionParams.put("window", "Boot");
        assertTrue(RuleValidator.validate(r) != null);
        r.actionParams.put("window", "Driver");
        r.actionParams.put("percent", "150");
        assertTrue(RuleValidator.validate(r) != null);
    }
}
