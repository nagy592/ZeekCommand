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

public class ProfileTest {
    // ----- the tracker -----

    @Test
    public void firstReadingIsOnlyTheStartingPoint() {
        ProfileTracker t = new ProfileTracker();
        assertTrue(t.update(1, 1, 0).isEmpty());
        assertEquals(Integer.valueOf(1), t.profile());
        assertEquals(Integer.valueOf(1), t.sub());
        assertTrue(t.update(1, 1, 5000).isEmpty());
    }

    @Test
    public void aProfileSwitchPassesThroughThirteenAndReportsOnce() {
        ProfileTracker t = new ProfileTracker();
        t.update(1, 1, 0);
        // The car shows 13 while it loads the other profile.
        assertTrue(t.update(13, 1, 1000).isEmpty());
        assertNull(t.profile());
        assertNull(t.sub());
        assertTrue(t.update(13, 1, 2000).isEmpty());
        // Profile 2 is loaded, with its own default sub profile 2.
        assertTrue(t.update(2, 2, 3000).isEmpty());
        assertNull("not steady yet", t.profile());
        assertTrue(t.update(2, 2, 4000).isEmpty());
        List<TriggerEvent> events = t.update(2, 2, 5000);
        assertEquals(2, events.size());
        assertEquals(TriggerType.PROFILE_SWITCHED, events.get(0).type);
        assertEquals("2", events.get(0).value);
        assertEquals(TriggerType.SUBPROFILE_SELECTED, events.get(1).type);
        assertEquals("2", events.get(1).value);
        assertEquals(Integer.valueOf(2), t.profile());
        assertEquals(Integer.valueOf(2), t.sub());
        assertTrue(t.update(2, 2, 6000).isEmpty());
    }

    @Test
    public void aSubProfileChangeAloneIsReportedOnceItHasLasted() {
        ProfileTracker t = new ProfileTracker();
        t.update(2, 2, 0);
        assertTrue(t.update(2, 1, 1000).isEmpty());
        List<TriggerEvent> events = t.update(2, 1, 3000);
        assertEquals(1, events.size());
        assertEquals(TriggerType.SUBPROFILE_SELECTED, events.get(0).type);
        assertEquals("1", events.get(0).value);
    }

    @Test
    public void aQuickChangeBackIsNotAnEvent() {
        ProfileTracker t = new ProfileTracker();
        t.update(1, 1, 0);
        assertTrue(t.update(1, 3, 1000).isEmpty());
        assertTrue(t.update(1, 1, 1700).isEmpty());
        assertTrue(t.update(1, 1, 6000).isEmpty());
    }

    @Test
    public void switchingBackToTheSameProfileAfterThirteenIsNoEvent() {
        ProfileTracker t = new ProfileTracker();
        t.update(1, 1, 0);
        t.update(13, 1, 1000);
        assertNull(t.profile());
        assertTrue(t.update(1, 1, 4000).isEmpty());
        assertEquals(Integer.valueOf(1), t.profile());
    }

    @Test
    public void unreadableOrOddNumbersAreUnknown() {
        ProfileTracker t = new ProfileTracker();
        assertTrue(t.update(null, null, 0).isEmpty());
        assertNull(t.profile());
        assertTrue(t.update(0, 1, 100).isEmpty());
        assertTrue(t.update(1, 9, 200).isEmpty());
        assertNull(t.profile());
        t.update(1, 1, 300);
        assertEquals(Integer.valueOf(1), t.profile());
        t.update(null, null, 400);
        assertNull(t.profile());
        t.reset();
        assertNull(t.profile());
    }

    // ----- switching -----

    private static final class FakeCar implements Profiles.Car {
        int profile = 1;
        int sub = 1;
        int target = -1;
        int busyReads;
        int loads;
        boolean ignoreLogin;
        boolean ignoreSub;
        final List<String> calls = new ArrayList<String>();

        @Override
        public Integer currentProfile() {
            if (busyReads > 0) {
                busyReads--;
                return 13;
            }
            if (target > 0) {
                profile = target;
                sub = target;
                target = -1;
            }
            return profile;
        }

        @Override
        public Integer currentSub() {
            return sub;
        }

        @Override
        public void login(int p) {
            calls.add("login " + p);
            if (ignoreLogin) return;
            target = p;
            busyReads = 3;
            loads++;
        }

        @Override
        public void selectSub(int s) {
            calls.add("sub " + s);
            if (!ignoreSub) sub = s;
        }
    }

    private static final Profiles.Wait NO_WAIT = () -> { };

    @Test
    public void switchesProfileThenSubProfileAndReadsBack() throws Exception {
        FakeCar car = new FakeCar();
        String text = Profiles.set(car, 2, 3, GearState.PARK, NO_WAIT);
        assertEquals("login 2", car.calls.get(0));
        assertEquals("sub 3", car.calls.get(1));
        assertEquals(2, car.profile);
        assertEquals(3, car.sub);
        assertTrue(text, text.contains("profile 1 to 2"));
        assertTrue(text, text.contains("sub profile 2 to 3"));
    }

    @Test
    public void nothingIsSentWhenAlreadyRight() throws Exception {
        FakeCar car = new FakeCar();
        String text = Profiles.set(car, 1, 1, GearState.PARK, NO_WAIT);
        assertTrue(car.calls.isEmpty());
        assertTrue(text, text.contains("already"));
    }

    @Test
    public void onlyTheSubProfileWhenProfileIsKept() throws Exception {
        FakeCar car = new FakeCar();
        Profiles.set(car, null, 2, GearState.PARK, NO_WAIT);
        assertEquals(1, car.calls.size());
        assertEquals("sub 2", car.calls.get(0));
    }

    @Test
    public void notInParkNothingHappens() {
        for (GearState gear : new GearState[] {GearState.DRIVE, GearState.REVERSE, GearState.UNKNOWN,
                GearState.OTHER, GearState.NO_CAR}) {
            FakeCar car = new FakeCar();
            try {
                Profiles.set(car, 2, null, gear, NO_WAIT);
                fail("should refuse in " + gear);
            } catch (Exception expected) {
                assertTrue(expected.getMessage(), expected.getMessage().contains("only changed in P"));
            }
            assertTrue(car.calls.isEmpty());
        }
    }

    @Test
    public void reportsWhenTheCarDoesNotFollow() {
        FakeCar car = new FakeCar();
        car.ignoreLogin = true;
        try {
            Profiles.set(car, 2, null, GearState.PARK, NO_WAIT);
            fail();
        } catch (Exception e) {
            assertTrue(e.getMessage(), e.getMessage().contains("DID NOT CHANGE"));
        }
        FakeCar other = new FakeCar();
        other.ignoreSub = true;
        try {
            Profiles.set(other, null, 3, GearState.PARK, NO_WAIT);
            fail();
        } catch (Exception e) {
            assertTrue(e.getMessage(), e.getMessage().contains("DID NOT CHANGE"));
        }
    }

    @Test
    public void refusesWhenTheCarDoesNotSayWhichProfileIsOn() {
        FakeCar car = new FakeCar();
        car.busyReads = 100;
        try {
            Profiles.set(car, 2, null, GearState.PARK, NO_WAIT);
            fail();
        } catch (Exception e) {
            assertTrue(e.getMessage(), e.getMessage().contains("does not say"));
        }
        assertTrue(car.calls.isEmpty());
    }

    @Test
    public void nothingChosenOrBadNumbersAreRefused() {
        for (Integer[] ask : new Integer[][] {{null, null}, {0, null}, {6, null}, {null, 4}}) {
            try {
                Profiles.set(new FakeCar(), ask[0], ask[1], GearState.PARK, NO_WAIT);
                fail();
            } catch (Exception expected) {
                assertNotNull(expected.getMessage());
            }
        }
    }

    // ----- rules -----

    private final List<Rule> rules = new ArrayList<Rule>();
    private final List<String> ran = new ArrayList<String>();
    private final List<String> log = new ArrayList<String>();
    private Integer profileNow = 2;
    private Integer subNow = 3;

    private final RuleEngine engine = new RuleEngine(
            () -> rules,
            rule -> {
                ran.add(rule.name);
                return "ok";
            },
            new Ports.Signals() {
                @Override public boolean available() { return true; }
                @Override public Boolean isParked() { return true; }
                @Override public Integer driverProfile() { return profileNow; }
                @Override public Integer subProfile() { return subNow; }
            },
            log::add,
            () -> LocalDateTime.of(2026, 12, 19, 12, 0),
            (delay, task) -> task.run());

    private Rule rule(String name, TriggerType trigger, String key, String value) {
        Rule r = Rule.create(name);
        r.trigger = trigger;
        r.triggerParams.put(key, value);
        r.actionParams.put("message", "hello");
        return r;
    }

    @Test
    public void triggerMatchesTheChosenProfileOrAny() {
        rules.add(rule("two", TriggerType.PROFILE_SWITCHED, "profile", "2"));
        rules.add(rule("any", TriggerType.PROFILE_SWITCHED, "profile", "Any"));
        assertEquals(2, engine.handle(TriggerEvent.profile(TriggerType.PROFILE_SWITCHED, "2")));
        assertEquals(1, engine.handle(TriggerEvent.profile(TriggerType.PROFILE_SWITCHED, "1")));
        assertEquals("[two, any, any]", ran.toString());
    }

    @Test
    public void subProfileTriggerMatchesItsOwnNumber() {
        rules.add(rule("sub3", TriggerType.SUBPROFILE_SELECTED, "sub", "3"));
        assertEquals(0, engine.handle(TriggerEvent.profile(TriggerType.SUBPROFILE_SELECTED, "2")));
        assertEquals(1, engine.handle(TriggerEvent.profile(TriggerType.SUBPROFILE_SELECTED, "3")));
        assertEquals(0, engine.handle(TriggerEvent.profile(TriggerType.PROFILE_SWITCHED, "3")));
    }

    @Test
    public void conditionsPassOnlyForTheProfileThatIsOn() {
        Rule r = Rule.create("only wife");
        r.trigger = TriggerType.GEAR_PARK;
        r.condition = ConditionType.PROFILE_IS;
        r.conditionParams.put("profile", "2");
        rules.add(r);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.GEAR_PARK)));
        profileNow = 1;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.GEAR_PARK)));
        // Switching, or not known: the rule stays blocked.
        profileNow = null;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.GEAR_PARK)));
        assertTrue(log.get(log.size() - 1), log.get(log.size() - 1).contains("unknown"));
    }

    @Test
    public void subProfileConditionAndExtras() {
        Rule r = Rule.create("sub 3");
        r.trigger = TriggerType.GEAR_PARK;
        r.condition = ConditionType.PROFILE_IS;
        r.conditionParams.put("profile", "2");
        ExtraCondition extra = new ExtraCondition(ConditionType.SUBPROFILE_IS, new java.util.LinkedHashMap<String, String>());
        extra.params.put("sub", "3");
        r.extras.add(extra);
        rules.add(r);
        assertEquals(1, engine.handle(TriggerEvent.of(TriggerType.GEAR_PARK)));
        subNow = 1;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.GEAR_PARK)));
        subNow = null;
        assertEquals(0, engine.handle(TriggerEvent.of(TriggerType.GEAR_PARK)));
    }

    @Test
    public void actionRuleValidation() {
        Rule r = Rule.create("switch");
        r.action = ActionType.SET_PROFILE;
        r.actionParams.put("profile", "Keep");
        r.actionParams.put("sub", "Keep");
        assertNotNull(RuleValidator.validate(r));
        r.actionParams.put("profile", "2");
        assertNull(RuleValidator.validate(r));
        r.actionParams.put("profile", "Keep");
        r.actionParams.put("sub", "3");
        assertNull(RuleValidator.validate(r));
        r.actionParams.put("sub", "9");
        assertNotNull(RuleValidator.validate(r));
        assertTrue(ActionType.SET_PROFILE.needsCar());
        assertFalse(ConditionType.PROFILE_IS.params()[0].choices.length == 0);
    }

    @Test
    public void triggerRuleValidatesWithAnyAndNumbers() {
        Rule r = rule("t", TriggerType.PROFILE_SWITCHED, "profile", "Any");
        assertNull(RuleValidator.validate(r));
        r.triggerParams.put("profile", "5");
        assertNull(RuleValidator.validate(r));
        r.triggerParams.put("profile", "7");
        assertNotNull(RuleValidator.validate(r));
        Rule s = rule("t", TriggerType.SUBPROFILE_SELECTED, "sub", "3");
        assertNull(RuleValidator.validate(s));
    }

    @Test
    public void numbersAndAny() {
        assertEquals(Integer.valueOf(3), Profiles.number(" 3 "));
        assertNull(Profiles.number("Keep"));
        assertNull(Profiles.number("Any"));
        assertNull(Profiles.number(null));
        assertTrue(Profiles.isAny(null));
        assertTrue(Profiles.isAny(" any "));
        assertFalse(Profiles.isAny("2"));
    }
}
