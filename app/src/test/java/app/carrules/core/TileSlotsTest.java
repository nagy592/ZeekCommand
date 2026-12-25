package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import org.junit.Test;

public class TileSlotsTest {
    @Test
    public void newRulesFillTheFirstFreeSlotsAndSavedOnesStay() {
        Map<String, Integer> saved = TileSlots.decode("b=7;a=0;gone=3");
        TreeMap<Integer, String> layout = TileSlots.layout(Arrays.asList("a", "b", "c", "d"), saved);
        assertEquals("a", layout.get(0));
        assertEquals("c", layout.get(1));
        assertEquals("d", layout.get(2));
        assertEquals("b", layout.get(7));
        assertNull(layout.get(3));
        assertEquals(1, TileSlots.pages(layout, 20));
        assertEquals(2, TileSlots.pages(TileSlots.layout(Arrays.asList("x"), TileSlots.decode("x=25")), 20));
    }

    @Test
    public void movingToAnEmptySlotLeavesAGapAndOntoATileSwaps() {
        TreeMap<Integer, String> layout = TileSlots.layout(Arrays.asList("a", "b", "c"), null);
        Map<String, Integer> moved = TileSlots.move(layout, "a", 12);
        assertEquals(Integer.valueOf(12), moved.get("a"));
        assertEquals(Integer.valueOf(1), moved.get("b"));
        layout = TileSlots.layout(Arrays.asList("a", "b", "c"), TileSlots.decode(TileSlots.encode(moved)));
        assertNull(layout.get(0));
        Map<String, Integer> swapped = TileSlots.move(layout, "c", 1);
        assertEquals(Integer.valueOf(1), swapped.get("c"));
        assertEquals(Integer.valueOf(2), swapped.get("b"));
    }
}
