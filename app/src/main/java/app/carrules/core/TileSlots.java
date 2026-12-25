package app.carrules.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Where each rule's tile sits on the tile screen. Slots are numbered across pages (page * perPage + cell), so a
 * tile can be left anywhere, with gaps. A rule with no saved slot, or whose slot another rule already holds,
 * goes in the first free slot, in the order the rules are saved. Stored as text: "id=slot;id=slot".
 */
public final class TileSlots {
    private TileSlots() {}

    /** Slot number to rule id, for the given rules (in saved order) and the saved slots. */
    public static TreeMap<Integer, String> layout(List<String> ruleIds, Map<String, Integer> saved) {
        TreeMap<Integer, String> bySlot = new TreeMap<Integer, String>();
        List<String> unplaced = new ArrayList<String>();
        for (String id : ruleIds) {
            Integer slot = saved == null ? null : saved.get(id);
            if (slot != null && slot >= 0 && !bySlot.containsKey(slot)) {
                bySlot.put(slot, id);
            } else {
                unplaced.add(id);
            }
        }
        int next = 0;
        for (String id : unplaced) {
            while (bySlot.containsKey(next)) next++;
            bySlot.put(next, id);
        }
        return bySlot;
    }

    /** How many pages the layout needs (at least one). */
    public static int pages(TreeMap<Integer, String> layout, int perPage) {
        if (layout.isEmpty()) return 1;
        return layout.lastKey() / perPage + 1;
    }

    /**
     * Moves a rule's tile to a slot. If another tile is there, the two swap places. Returns the new saved
     * slots for every rule in the layout.
     */
    public static Map<String, Integer> move(TreeMap<Integer, String> layout, String ruleId, int target) {
        Map<String, Integer> slots = new LinkedHashMap<String, Integer>();
        for (Map.Entry<Integer, String> e : layout.entrySet()) slots.put(e.getValue(), e.getKey());
        Integer from = slots.get(ruleId);
        if (from == null || target < 0 || from == target) return slots;
        String other = layout.get(target);
        slots.put(ruleId, target);
        if (other != null) slots.put(other, from);
        return slots;
    }

    public static Map<String, Integer> decode(String text) {
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        if (text == null) return out;
        for (String part : text.split(";")) {
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                out.put(part.substring(0, eq), Integer.valueOf(part.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
                // A broken entry is dropped; that tile goes to the first free slot.
            }
        }
        return out;
    }

    public static String encode(Map<String, Integer> slots) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : slots.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }
}
