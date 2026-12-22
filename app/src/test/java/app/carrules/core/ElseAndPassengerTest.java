package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class ElseAndPassengerTest {
    private static final double LAT = -36.85;
    private static final double LON = 174.76;

    private final List<Rule> rules = new ArrayList<Rule>();
    private final List<String> ran = new ArrayList<String>();
    private final List<String> log = new ArrayList<String>();
    private Boolean seated = null;

    private final RuleEngine engine = new RuleEngine(
            () -> rules,
            rule -> {
                ran.add(rule.name + "=" + rule.actionParams.get("percent"));
                return "ok";
            },
            new Ports.Signals() {
                @Override public boolean available() { return true; }
                @Override public Boolean isParked() { return true; }
                @Override public Boolean passengerSeated() { return seated; }
            },
            log::add,
            () -> LocalDateTime.of(2026, 12, 19, 12, 0),
            (delay, task) -> task.run());

    private Rule home() {
        Rule r = Rule.create("Home tailgate");
        r.trigger = TriggerType.PLACE_PARKED;
        r.triggerParams.put("places", "-36.85000,174.76000");
        r.triggerParams.put("radius", "150");
        r.action = ActionType.TAILGATE;
        r.actionParams.put("percent", "85");
        r.elseParams = new LinkedHashMap<String, String>();
        r.elseParams.put("percent", "100");
        return r;
    }

    @Test
    public void elseFiresOnParkingAwayAndNotWhileStillParkedThere() {
        PlaceTracker t = new PlaceTracker();
        Rule r = home();
        // Driving, nothing yet.
        assertFalse(t.updateElse(r, -36.80, LON, 5f, GearState.DRIVE));
        // Parks away from home: the ELSE applies.
        assertTrue(t.updateElse(r, -36.80, LON, 5f, GearState.PARK));
        // Still parked there: no repeat.
        assertFalse(t.updateElse(r, -36.80, LON, 5f, GearState.PARK));
        // Parked at home: the main branch fires, the else does not.
        assertTrue(t.update(r, LAT, LON, 5f, GearState.PARK));
        assertFalse(t.updateElse(r, LAT, LON, 5f, GearState.PARK));
        // Drives off and parks elsewhere again.
        assertFalse(t.updateElse(r, -36.80, LON, 5f, GearState.DRIVE));
        assertTrue(t.updateElse(r, -36.80, LON, 5f, GearState.PARK));
    }

    @Test
    public void elseFiresOnTheFirstSampleWhenAlreadyParkedAway() {
        PlaceTracker t = new PlaceTracker();
        assertTrue(t.updateElse(home(), -36.80, LON, 5f, GearState.PARK));
    }

    @Test
    public void elseNeverRunsForOtherTriggers() {
        PlaceTracker t = new PlaceTracker();
        Rule r = home();
        r.trigger = TriggerType.PLACE_ARRIVED;
        assertFalse(t.updateElse(r, -36.80, LON, 5f, GearState.PARK));
    }

    @Test
    public void engineRunsTheElseValuesAndNotTheMainOnes() {
        rules.add(home());
        assertEquals(1, engine.handleElse(rules.get(0).id));
        assertEquals("Home tailgate (else)=100", ran.get(0));
        // The ordinary branch still uses its own value.
        assertEquals(1, engine.handle(TriggerEvent.place(TriggerType.PLACE_PARKED, rules.get(0).id)));
        assertEquals("Home tailgate=85", ran.get(1));
    }

    @Test
    public void elseObeysTheConditionsAndSkipsRulesWithoutOne() {
        Rule r = home();
        r.condition = ConditionType.PASSENGER_OUT;
        rules.add(r);
        seated = true;
        assertEquals(0, engine.handleElse(r.id));
        assertTrue(ran.isEmpty());
        Rule plain = home();
        plain.elseParams = null;
        rules.clear();
        rules.add(plain);
        assertEquals(0, engine.handleElse(plain.id));
        assertTrue(ran.isEmpty());
    }

    @Test
    public void elseIsRefusedWhereItMakesNoSense() {
        Rule r = home();
        assertNull(RuleValidator.validate(r));
        r.trigger = TriggerType.PLACE_ARRIVED;
        assertNotNull(RuleValidator.validate(r));
        r = home();
        r.elseParams.put("percent", "5");
        assertTrue(RuleValidator.validate(r).startsWith("ELSE:"));
        r = home();
        r.action = ActionType.PASSENGER_CLIMATE;
        assertNotNull(RuleValidator.validate(r));
    }

    @Test
    public void passengerConditionsFollowTheSeat() {
        Rule r = Rule.create("p");
        r.trigger = TriggerType.SCREEN_ON;
        r.condition = ConditionType.PASSENGER_IN;
        rules.add(r);
        seated = true;
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        seated = false;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        r.condition = ConditionType.PASSENGER_OUT;
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        // Unknown seat blocks either way.
        seated = null;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        r.condition = ConditionType.PASSENGER_IN;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    // ----- seats -----

    private final java.util.Map<String, Boolean> seats = new java.util.HashMap<String, Boolean>();

    private final RuleEngine seatEngine = new RuleEngine(
            () -> rules,
            rule -> {
                ran.add(rule.name);
                return "ok";
            },
            new Ports.Signals() {
                @Override public boolean available() { return true; }
                @Override public Boolean isParked() { return true; }
                @Override public Boolean seatOccupied(String seat) { return seats.get(Seats.normalise(seat)); }
            },
            log::add,
            () -> LocalDateTime.of(2026, 12, 19, 12, 0),
            (delay, task) -> task.run());

    @Test
    public void rearSeatTriggersMatchOnlyTheirOwnSeat() {
        Rule left = Rule.create("left");
        left.trigger = TriggerType.PASSENGER_SEATED;
        left.triggerParams.put("seat", "Rear left");
        Rule old = Rule.create("old");
        old.trigger = TriggerType.PASSENGER_SEATED;
        rules.add(left);
        rules.add(old);
        assertEquals(1, seatEngine.handle(TriggerEvent.seat(TriggerType.PASSENGER_SEATED, "Rear left")));
        assertEquals("[left]", ran.toString());
        ran.clear();
        // Front events, also those carrying no seat, go to the rule without a seat.
        assertEquals(1, seatEngine.handle(TriggerEvent.of(TriggerType.PASSENGER_SEATED)));
        assertEquals("[old]", ran.toString());
        ran.clear();
        assertEquals(0, seatEngine.handle(TriggerEvent.seat(TriggerType.PASSENGER_SEATED, "Rear right")));
        assertEquals(0, seatEngine.handle(TriggerEvent.seat(TriggerType.PASSENGER_LEFT, "Rear left")));
    }

    @Test
    public void rearSeatConditionsReadTheirOwnSeat() {
        Rule r = Rule.create("c");
        r.trigger = TriggerType.SCREEN_ON;
        r.condition = ConditionType.PASSENGER_IN;
        r.conditionParams.put("seat", "Rear middle");
        rules.add(r);
        seats.put("Rear middle", Boolean.TRUE);
        seats.put("Front", Boolean.FALSE);
        assertEquals(1, seatEngine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        seats.put("Rear middle", Boolean.FALSE);
        assertEquals(0, seatEngine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        r.condition = ConditionType.PASSENGER_OUT;
        assertEquals(1, seatEngine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
        seats.remove("Rear middle");
        assertEquals(0, seatEngine.handle(TriggerEvent.of(TriggerType.SCREEN_ON)));
    }

    @Test
    public void seatNamesAndZones() {
        assertEquals("Front", Seats.normalise(null));
        assertEquals("Rear left", Seats.normalise(" rear LEFT "));
        assertEquals(0x10, Seats.zone("Rear left"));
        assertEquals(0x80, Seats.zone("Rear middle"));
        assertEquals(0x40, Seats.zone("Rear right"));
        assertEquals(0, Seats.zone("Front"));
        assertFalse(Seats.isRear("Front"));
        assertEquals("REAR LEFT PASSENGER GETS IN", Seats.line("Rear left", true, true));
        assertEquals("FRONT PASSENGER IS OUT", Seats.line(null, false, false));
    }

    @Test
    public void rearTrackerReadsOneAndTwo() {
        SeatTracker t = SeatTracker.rear();
        assertNull(t.update(255, 0));
        assertEquals(Boolean.FALSE, t.update(1, 100));
        assertEquals(Boolean.FALSE, t.update(2, 200));
        assertEquals(Boolean.TRUE, t.update(2, 3300));
        assertEquals(Boolean.TRUE, t.update(1, 3400));
        assertEquals(Boolean.FALSE, t.update(1, 13500));
    }

    @Test
    public void seatChoiceIsValidated() {
        Rule r = Rule.create("v");
        r.trigger = TriggerType.PASSENGER_SEATED;
        r.triggerParams.put("seat", "Rear middle");
        r.action = ActionType.WEBHOOK;
        r.actionParams.put("url", "http://x.local/a");
        r.actionParams.put("method", "GET");
        assertNull(RuleValidator.validate(r));
        r.triggerParams.put("seat", "Boot");
        assertNotNull(RuleValidator.validate(r));
    }
}
