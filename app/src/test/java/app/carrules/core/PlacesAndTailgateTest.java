package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class PlacesAndTailgateTest {
    private static final double LAT = -36.85;
    private static final double LON = 174.76;

    private static Rule rule(TriggerType type) {
        Rule r = Rule.create("Garage");
        r.trigger = type;
        r.triggerParams.put("places", "-36.85000,174.76000;-36.90000,174.80000");
        r.triggerParams.put("radius", "150");
        r.action = ActionType.TAILGATE;
        r.actionParams.put("percent", "70");
        return r;
    }

    @Test
    public void placesSurviveSavingAndAnEmptyListIsRefused() {
        assertEquals(2, Places.parse(Places.encode(Places.parse("-36.85,174.76;-36.9,174.8"))).size());
        assertEquals(1, Places.parse("rubbish;-36.85,174.76;200,1").size());
        Rule r = rule(TriggerType.PLACE_PARKED);
        assertNull(RuleValidator.validate(r));
        r.triggerParams.put("places", "");
        assertEquals("Press ADD CURRENT LOCATION first.", RuleValidator.validate(r));
    }

    @Test
    public void arrivesOnceAtEitherPlaceAndNotAgainForAWobble() {
        PlaceTracker t = new PlaceTracker();
        Rule r = rule(TriggerType.PLACE_ARRIVED);
        assertFalse(t.update(r, -36.80, LON, 5f, GearState.DRIVE));
        assertTrue(t.update(r, LAT, LON, 5f, GearState.DRIVE));
        // About 180 m out: past the radius, not yet counted as gone.
        assertFalse(t.update(r, LAT + 0.0016, LON, 5f, GearState.DRIVE));
        assertFalse(t.update(r, LAT, LON, 5f, GearState.DRIVE));
        assertFalse(t.update(r, -36.80, LON, 5f, GearState.DRIVE));
        assertTrue(t.update(r, -36.90, 174.80, 5f, GearState.DRIVE));
        // A rough fix is ignored.
        assertFalse(t.update(r, -36.80, LON, 900f, GearState.DRIVE));
    }

    @Test
    public void parkedThereFiresOnShiftingToP() {
        PlaceTracker t = new PlaceTracker();
        Rule there = rule(TriggerType.PLACE_PARKED);
        Rule away = rule(TriggerType.PLACE_PARKED_AWAY);
        away.id = "other";
        assertFalse(t.update(there, LAT, LON, 5f, GearState.DRIVE));
        assertFalse(t.update(away, LAT, LON, 5f, GearState.DRIVE));
        assertTrue(t.update(there, LAT, LON, 5f, GearState.PARK));
        assertFalse(t.update(away, LAT, LON, 5f, GearState.PARK));
        assertFalse(t.update(away, -36.80, LON, 5f, GearState.DRIVE));
        assertTrue(t.update(away, -36.80, LON, 5f, GearState.PARK));
        assertFalse(t.update(away, -36.80, LON, 5f, GearState.PARK));
    }

    private static final class Gate implements Tailgate.Car {
        Integer value = 95;
        int writes;
        boolean stubborn;

        public Integer read() {
            return value;
        }

        public void write(int percent) {
            writes++;
            if (!stubborn) value = percent;
        }
    }

    private static final PassengerClimate.Pause NONE = new PassengerClimate.Pause() {
        public void forTheCarToAct() {}
    };

    @Test
    public void tailgateIsOnlyChangedInParkAndChecked() throws Exception {
        Gate car = new Gate();
        try {
            Tailgate.set(car, 70, GearState.DRIVE, NONE);
            fail();
        } catch (IllegalStateException expected) {
            assertEquals(0, car.writes);
        }
        assertEquals("tailgate height now 70% (was 95%)", Tailgate.set(car, 70, GearState.PARK, NONE));
        car.stubborn = true;
        try {
            Tailgate.set(car, 80, GearState.PARK, NONE);
            fail();
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("DID NOT CHANGE"));
        }
    }

    @Test
    public void finishedChargingIsNoticedOnce() {
        ChargeTracker charge = new ChargeTracker();
        charge.update(0x24130202);
        assertFalse(charge.finished());
        assertEquals(TriggerType.CHARGING_STOPPED, charge.update(0x24130203));
        assertTrue(charge.finished());
        charge.update(0x24130203);
        assertFalse(charge.finished());
    }
}
