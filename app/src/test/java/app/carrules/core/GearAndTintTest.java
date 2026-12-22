package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GearAndTintTest {
    @Test
    public void gearNumbersSeenInTheCar() {
        assertEquals(GearState.PARK, GearState.fromSensor(2097712));
        assertEquals(GearState.DRIVE, GearState.fromSensor(2097696));
        assertEquals(GearState.OTHER, GearState.fromSensor(0x00200210));
        assertEquals(GearState.UNKNOWN, GearState.fromSensor(0));
        assertEquals(GearState.UNKNOWN, GearState.fromSensor(-1));
    }

    @Test
    public void editingOnlyInParkOrWithoutACar() {
        assertTrue(GearState.PARK.editingAllowed());
        assertTrue(GearState.NO_CAR.editingAllowed());
        assertFalse(GearState.DRIVE.editingAllowed());
        assertFalse(GearState.OTHER.editingAllowed());
        assertFalse(GearState.UNKNOWN.editingAllowed());
        assertNull(GearState.UNKNOWN.parked());
        assertEquals(Boolean.FALSE, GearState.DRIVE.parked());
    }

    @Test
    public void gearEventsFireOnChangesOnly() {
        GearTracker t = new GearTracker();
        assertNull(t.update(GearState.UNKNOWN));
        assertNull(t.update(GearState.PARK));
        assertNull(t.update(GearState.PARK));
        assertEquals(TriggerType.GEAR_DRIVE, t.update(GearState.DRIVE));
        assertNull(t.update(GearState.UNKNOWN));
        assertNull(t.update(GearState.DRIVE));
        assertNull(t.update(GearState.OTHER));
        assertEquals(TriggerType.GEAR_PARK, t.update(GearState.PARK));
    }

    @Test
    public void chosenColoursStayReadable() {
        int[] choices = {0xFFE5484D, 0xFFF97316, 0xFFFFD60A, 0xFF22C55E, 0xFF3B82F6, 0xFF8B5CF6, 0xFFEC4899,
            Tint.WHITE, Tint.BLACK, 0xFF000080};
        int darkPanel = 0xFF171C20;
        int lightPanel = 0xFFFFFFFF;
        for (int c : choices) {
            int onDark = Tint.readableOn(c, darkPanel, 4.5);
            int onLight = Tint.readableOn(c, lightPanel, 4.0);
            assertTrue(Tint.contrast(onDark, darkPanel) >= 4.5);
            assertTrue(Tint.contrast(onLight, lightPanel) >= 4.0);
            assertTrue(Tint.contrast(Tint.inkFor(onDark), onDark) >= 4.0);
            assertTrue(Tint.contrast(Tint.inkFor(onLight), onLight) >= 4.0);
        }
    }

    @Test
    public void everyDriveModeChoiceMapsToACarNumber() {
        for (String choice : ActionType.SET_DRIVE_MODE.params()[0].choices) {
            if (DriveMode.LAST_USED.equals(choice)) continue;
            DriveMode mode = DriveMode.fromLabel(choice);
            assertTrue(choice, mode != null);
            assertEquals(mode, DriveMode.fromCode(mode.code));
        }
        assertEquals(570491139, DriveMode.SPORT.code);
    }

    @Test
    public void driveModeRuleIsValidInAnyGear() {
        Rule rule = Rule.create("Sport on D");
        rule.trigger = TriggerType.GEAR_DRIVE;
        rule.action = ActionType.SET_DRIVE_MODE;
        rule.actionParams.put("mode", "Sport");
        assertNull(RuleValidator.validate(rule));
        rule.actionParams.put("mode", "Ludicrous");
        assertTrue(RuleValidator.validate(rule) != null);
    }

    @Test
    public void mixingEnds() {
        assertEquals(0xFF102030, Tint.mix(0xFF102030, Tint.WHITE, 0f));
        assertEquals(Tint.WHITE, Tint.mix(0xFF102030, Tint.WHITE, 1f));
    }
}
