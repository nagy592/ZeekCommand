package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class PassengerClimateTest {
    private static final class FakeCar implements PassengerClimate.Car {
        final Map<PassengerClimate.Item, Number> now = new HashMap<PassengerClimate.Item, Number>();
        final List<PassengerClimate.Item> written = new ArrayList<PassengerClimate.Item>();
        PassengerClimate.Item stubborn;

        public Number read(PassengerClimate.Item item) {
            return now.get(item);
        }

        public void write(PassengerClimate.Item item, Number value) {
            written.add(item);
            if (item != stubborn) now.put(item, value);
        }
    }

    private static final PassengerClimate.Pause NONE = new PassengerClimate.Pause() {
        public void forTheCarToAct() {}
    };

    @Test
    public void savesAndPutsBackOnlyWhatDiffers() throws Exception {
        FakeCar car = new FakeCar();
        car.now.put(PassengerClimate.Item.VENTS, 0);
        car.now.put(PassengerClimate.Item.AIRFLOW, 0x10070101);
        car.now.put(PassengerClimate.Item.TEMPERATURE, 19f);

        String stored = PassengerClimate.encode(PassengerClimate.readAll(car, PassengerClimate.Part.PASSENGER));
        Map<PassengerClimate.Item, Number> saved = PassengerClimate.decode(stored);
        // A large mode number must come back exactly.
        assertEquals(0x10070101, saved.get(PassengerClimate.Item.AIRFLOW).intValue());
        assertEquals(3, saved.size());

        car.now.put(PassengerClimate.Item.VENTS, 1);
        car.now.put(PassengerClimate.Item.TEMPERATURE, 22f);
        PassengerClimate.Result result = PassengerClimate.apply(car, saved, PassengerClimate.Part.PASSENGER, NONE);

        assertTrue(result.text, result.ok);
        assertEquals(2, car.written.size());
        assertTrue(result.text, result.text.contains("Airflow mode: already mode 1"));
        assertTrue(result.text, result.text.contains("Side vent: now closed"));
        assertTrue(result.text, result.text.contains("Temperature: now 19.0"));
    }

    @Test
    public void autoIsSetFirstAndKeepsItsOwnLevel() throws Exception {
        FakeCar car = new FakeCar();
        car.now.put(PassengerClimate.Item.AUTO_HEAT, 0);
        car.now.put(PassengerClimate.Item.SEAT_HEAT, 0x10050202);
        car.now.put(PassengerClimate.Item.AUTO_VENT, 1);
        car.now.put(PassengerClimate.Item.SEAT_VENT, 0);
        PassengerClimate.Result result = PassengerClimate.apply(car, PassengerClimate.decode(
                "p_seat_heat=0;p_seat_vent=0;p_auto_heat=1;p_auto_vent=0"), PassengerClimate.Part.PASSENGER, NONE);

        assertTrue(result.text, result.ok);
        assertEquals(1, car.now.get(PassengerClimate.Item.AUTO_HEAT).intValue());
        assertTrue(result.text, result.text.contains("Seat heating: left to auto"));
        // The level was not touched while auto is wanted.
        assertFalse(car.written.contains(PassengerClimate.Item.SEAT_HEAT));
        assertEquals(PassengerClimate.Item.AUTO_HEAT, car.written.get(0));
        assertEquals(PassengerClimate.Item.AUTO_VENT, car.written.get(1));
    }

    @Test
    public void seatFunctionsUseTheOtherZoneAndOldSeatValuesAreDropped() {
        assertEquals(0x1, PassengerClimate.Item.VENTS.zone);
        assertEquals(0x1, PassengerClimate.Item.TEMPERATURE.zone);
        assertEquals(0x4, PassengerClimate.Item.SEAT_HEAT.zone);
        assertEquals(0x4, PassengerClimate.Item.SEAT_VENT.zone);
        assertEquals(0x4, PassengerClimate.Item.AUTO_HEAT.zone);
        assertEquals(0x4, PassengerClimate.Item.AUTO_VENT.zone);
        // Saved by 0.7.0 and 0.7.1 from the driver's seat.
        assertEquals(1, PassengerClimate.decode("vents=0;auto_heat=1;seat_heat=0;seat_vent=0").size());
    }

    @Test
    public void aClimateRuleNeedsSettingsBeforeItCanBeSaved() {
        Rule rule = Rule.create("Passenger");
        rule.trigger = TriggerType.PASSENGER_SEATED;
        rule.action = ActionType.PASSENGER_CLIMATE;
        assertEquals("Press SAVE CURRENT first.", RuleValidator.validate(rule));
        rule.actionParams.put("saved", "vents=0;temperature=21.0");
        assertEquals(null, RuleValidator.validate(rule));
    }

    @Test
    public void theCentreVentIsSavedAndPutBackOnItsOwn() throws Exception {
        assertEquals(0x4, PassengerClimate.Item.CENTRE_VENT.zone);
        FakeCar car = new FakeCar();
        car.now.put(PassengerClimate.Item.VENTS, 1);
        car.now.put(PassengerClimate.Item.CENTRE_VENT, 0);
        Map<PassengerClimate.Item, Number> saved = PassengerClimate.decode(
                PassengerClimate.encode(PassengerClimate.readAll(car, PassengerClimate.Part.PASSENGER)));

        car.now.put(PassengerClimate.Item.CENTRE_VENT, 1);
        PassengerClimate.Result result = PassengerClimate.apply(car, saved, PassengerClimate.Part.PASSENGER, NONE);

        assertTrue(result.text, result.ok);
        assertEquals(1, car.written.size());
        assertTrue(result.text, result.text.contains("Side vent: already open"));
        assertTrue(result.text, result.text.contains("Centre vent: now closed"));
    }

    @Test
    public void saysWhenTheCarIgnoresACommand() throws Exception {
        FakeCar car = new FakeCar();
        car.now.put(PassengerClimate.Item.VENTS, 1);
        car.stubborn = PassengerClimate.Item.VENTS;
        PassengerClimate.Result result = PassengerClimate.apply(car,
                PassengerClimate.decode("vents=0"), PassengerClimate.Part.PASSENGER, NONE);
        assertFalse(result.ok);
        assertTrue(result.text, result.text.contains("DID NOT CHANGE (still open)"));
        assertFalse(PassengerClimate.apply(car, PassengerClimate.decode(""), PassengerClimate.Part.PASSENGER, NONE).ok);
    }

    @Test
    public void eachPartTouchesOnlyItsOwnZonesAndSharesTheFrontFan() throws Exception {
        FakeCar car = new FakeCar();
        for (PassengerClimate.Item item : PassengerClimate.Item.values()) {
            car.now.put(item, item.decimal ? (Number) 21f : (Number) 1);
        }
        Map<PassengerClimate.Item, Number> saved =
                PassengerClimate.readAll(car, PassengerClimate.Part.ALL);
        assertEquals(PassengerClimate.Item.values().length, saved.size());
        for (PassengerClimate.Item item : PassengerClimate.Item.values()) {
            car.now.put(item, item.decimal ? (Number) 25f : (Number) 0);
        }

        assertTrue(PassengerClimate.apply(car, saved, PassengerClimate.Part.DRIVER, NONE).ok);
        for (PassengerClimate.Item item : car.written) {
            assertTrue(item.name(), item.name().startsWith("D_") || item == PassengerClimate.Item.FRONT_FAN);
        }
        assertTrue(car.written.contains(PassengerClimate.Item.FRONT_FAN));

        car.written.clear();
        assertTrue(PassengerClimate.apply(car, saved, PassengerClimate.Part.REAR, NONE).ok);
        assertFalse(car.written.isEmpty());
        for (PassengerClimate.Item item : car.written) assertTrue(item.name(), item.name().startsWith("R_"));
        assertEquals(0x80, PassengerClimate.Item.R_FAN.zone);
        assertEquals(0x8, PassengerClimate.Item.FRONT_FAN.zone);
        assertEquals(0x1, PassengerClimate.Item.D_SEAT_HEAT.zone);
        assertEquals(0x4, PassengerClimate.Item.D_TEMPERATURE.zone);
    }

    @Test
    public void anOlderPassengerListSaysWhatItLacksAndKeepsOtherPartsWhenSavedAgain() {
        Map<PassengerClimate.Item, Number> old = PassengerClimate.decode("vents=0;temperature=21.0;d_vents=1");
        String missing = PassengerClimate.missing(old, PassengerClimate.Part.PASSENGER);
        assertTrue(missing, missing.contains("Centre vent") && missing.contains("Front fan"));
        assertTrue(PassengerClimate.hasSettings(old, PassengerClimate.Part.PASSENGER));
        assertFalse(PassengerClimate.hasSettings(PassengerClimate.decode("fan_front=268566788"),
                PassengerClimate.Part.DRIVER));
        Map<PassengerClimate.Item, Number> merged = PassengerClimate.merge(old,
                PassengerClimate.decode("vents=1;fan_front=268566788"), PassengerClimate.Part.PASSENGER);
        assertEquals("vents=1;fan_front=268566788;d_vents=1", PassengerClimate.encode(merged));
        assertTrue(PassengerClimate.describe(merged, PassengerClimate.Part.ALL),
                PassengerClimate.describe(merged, PassengerClimate.Part.ALL).contains("Passenger side vent"));
        assertTrue(PassengerClimate.describe(merged, PassengerClimate.Part.PASSENGER).contains("Front fan: level 4"));
    }

    @Test
    public void placeNamesAreKeptAndCleaned() {
        String text = "-36.85000,174.76000,Home;-36.90000,174.80000";
        assertEquals(2, Places.parse(text).size());
        assertEquals("Home", Places.names(text).get(0));
        assertEquals("", Places.names(text).get(1));
        assertEquals(text, Places.encode(Places.parse(text), Places.names(text)));
        java.util.List<String> odd = java.util.Arrays.asList("Work; car, park", "");
        assertEquals("Work  car  park", Places.names(Places.encode(Places.parse(text), odd)).get(0));
    }

    @Test
    public void cabinModesFireOnAChangeOnly() {
        ModeTracker pet = new ModeTracker(TriggerType.PET_ON, TriggerType.PET_OFF);
        assertEquals(null, pet.update(null));
        assertEquals(null, pet.update(0));
        assertEquals(TriggerType.PET_ON, pet.update(1));
        assertEquals(null, pet.update(255));
        assertEquals(null, pet.update(1));
        assertEquals(TriggerType.PET_OFF, pet.update(0));
    }
}
