package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MenuAndMemoryTest {
    @Test
    public void everyTriggerAndActionIsInExactlyOneGroup() {
        int triggers = 0;
        for (Menu.When group : Menu.When.values()) triggers += group.choices().length;
        assertEquals(TriggerType.values().length, triggers);
        for (TriggerType t : TriggerType.values()) assertNotNull(t.name(), Menu.When.of(t));
        int actions = 0;
        for (Menu.Then group : Menu.Then.values()) actions += group.choices().length;
        assertEquals(ActionType.values().length, actions);
        for (ActionType a : ActionType.values()) assertNotNull(a.name(), Menu.Then.of(a));
    }

    @Test
    public void remembersTheModeAtParkingAndNotTheStartupDefault() {
        DriveMemory memory = new DriveMemory();
        assertNull(memory.update(GearState.PARK, DriveMode.COMFORT.code));
        assertNull(memory.update(GearState.DRIVE, DriveMode.COMFORT.code));
        assertNull(memory.update(GearState.DRIVE, DriveMode.SPORT.code));
        assertNull(memory.update(GearState.UNKNOWN, DriveMode.COMFORT.code));
        assertNull(memory.update(GearState.REVERSE, null));
        assertEquals(DriveMode.SPORT, memory.update(GearState.PARK, DriveMode.SPORT.code));
        // Still parked, or started again in the car's default: nothing new to remember.
        assertNull(memory.update(GearState.PARK, DriveMode.COMFORT.code));
    }

    @Test
    public void leavingParkAndReverseAreNoticed() {
        assertEquals(GearState.REVERSE, GearState.fromSensor(0x00200240));
        assertFalse(GearState.REVERSE.editingAllowed());
        GearTracker gears = new GearTracker();
        gears.update(GearState.PARK);
        assertFalse(gears.leftPark());
        assertEquals(TriggerType.GEAR_REVERSE, gears.update(GearState.REVERSE));
        assertTrue(gears.leftPark());
        assertEquals(TriggerType.GEAR_DRIVE, gears.update(GearState.DRIVE));
        assertFalse(gears.leftPark());
    }

    @Test
    public void chargingStartsAndStops() {
        ChargeTracker charge = new ChargeTracker();
        assertNull(charge.update(0x2413020A));
        assertNull(charge.update(0x24130209));
        assertEquals(TriggerType.CHARGING_STARTED, charge.update(0x24130202));
        assertNull(charge.update(0x2413020B));
        assertNull(charge.update(null));
        assertNull(charge.update(0x24130202));
        assertEquals(TriggerType.CHARGING_STOPPED, charge.update(0x24130203));
    }

    @Test
    public void lastUsedIsAValidDriveModeRule() {
        Rule rule = Rule.create("Last used");
        rule.trigger = TriggerType.GEAR_DRIVE;
        rule.action = ActionType.SET_DRIVE_MODE;
        rule.actionParams.put("mode", DriveMode.LAST_USED);
        assertNull(RuleValidator.validate(rule));
    }
}
