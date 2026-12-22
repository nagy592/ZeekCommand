package app.carrules.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SeatTrackerTest {
    @Test
    public void countsAChangeOnlyOnceItHasLasted() {
        SeatTracker seat = new SeatTracker();
        assertNull(seat.update(null, 0));
        assertEquals(false, seat.update(SeatTracker.EMPTY, 0));
        assertEquals(false, seat.update(SeatTracker.OCCUPIED, 1000));
        assertEquals(false, seat.update(SeatTracker.OCCUPIED, 3900));
        assertEquals(true, seat.update(SeatTracker.OCCUPIED, 4000));
        // Shifting in the seat for a moment does not count as leaving.
        assertEquals(true, seat.update(SeatTracker.EMPTY, 5000));
        assertEquals(true, seat.update(SeatTracker.OCCUPIED, 6000));
        assertEquals(true, seat.update(SeatTracker.EMPTY, 14000));
        assertEquals(true, seat.update(SeatTracker.EMPTY, 23000));
        assertEquals(false, seat.update(SeatTracker.EMPTY, 24000));
    }
}
