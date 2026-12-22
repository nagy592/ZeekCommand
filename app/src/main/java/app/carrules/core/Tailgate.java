package app.carrules.core;

/**
 * Sets how far the power tailgate opens. Only in P: what the number does has been read from the car but
 * not yet proven by writing it.
 */
public final class Tailgate {
    public static final int FUNCTION_PERCENT = 0x21110200;

    public interface Car {
        Integer read() throws Exception;

        void write(int percent) throws Exception;
    }

    private Tailgate() {}

    public static String set(Car car, int percent, GearState gear, PassengerClimate.Pause pause) throws Exception {
        if (gear != GearState.PARK) {
            throw new IllegalStateException("Not sent: the tailgate height is only changed in P.");
        }
        Integer before = car.read();
        if (before == null || before < 0 || before > 100) {
            throw new IllegalStateException("Not sent: the car does not report a tailgate height.");
        }
        if (before == percent) return "tailgate height already " + percent + "%";
        car.write(percent);
        pause.forTheCarToAct();
        Integer after = car.read();
        if (after == null || after != percent) {
            throw new IllegalStateException("Tailgate height DID NOT CHANGE (still "
                    + (after == null ? "unknown" : after + "%") + ")");
        }
        return "tailgate height now " + percent + "% (was " + before + "%)";
    }
}
