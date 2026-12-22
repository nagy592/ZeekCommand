package app.carrules;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ReflTest {
    /** Like the car objects that made COMPARE report changes although nothing had happened. */
    public static class Plain {
        private final int angle;

        Plain(int angle) {
            this.angle = angle;
        }

        public int getAngle() {
            return angle;
        }
    }

    public static class Silent {}

    @Test
    public void twoObjectsWithTheSameContentLookTheSame() {
        assertEquals(Refl.show(new Plain(3)), Refl.show(new Plain(3)));
        assertEquals("Plain{getAngle=3}", Refl.show(new Plain(3)));
        assertEquals("Plain{getAngle=4}", Refl.show(new Plain(4)));
        assertEquals("Silent{}", Refl.show(new Silent()));
    }

    @Test
    public void hashNumbersInsideOtherTextAreRemoved() {
        assertEquals("[Silent]", Refl.show(java.util.Arrays.asList(new Silent()))
                .replace("app.carrules.ReflTest$", ""));
        assertEquals("me@cafe.example", Refl.show("me@cafe.example"));
        assertEquals("42 (0x2a)", Refl.show(42));
    }
}
