package app.carrules.core;

import java.time.LocalDateTime;

/** Small interfaces that keep the engine free of Android classes so it can be unit tested. */
public final class Ports {
    private Ports() {}

    public interface Clock {
        LocalDateTime now();
    }

    /** Vehicle state. Returns false/null until a real signal source is implemented. */
    public interface Signals {
        boolean available();

        /** TRUE parked, FALSE not parked, null unknown. */
        Boolean isParked();

        /**
         * Whether the door ("Driver", "Passenger", "Rear right", "Rear left" or "All") is open. "All" is TRUE
         * when any door is open and FALSE when all are closed. Null if unknown.
         */
        default Boolean doorOpen(String door) {
            return null;
        }

        /**
         * Whether the window ("Driver", "Passenger", "Rear L", "Rear R" or "All") is open, however little.
         * "All" is TRUE when any window is open and FALSE when all are closed. Null if unknown.
         */
        default Boolean windowOpen(String window) {
            return null;
        }

        /** TRUE if someone sits in that seat (see Seats), FALSE if it is empty, null unknown. */
        default Boolean seatOccupied(String seat) {
            return Seats.FRONT.equals(Seats.normalise(seat)) ? passengerSeated() : null;
        }

        /** TRUE if someone sits in the front passenger seat, FALSE if it is empty, null unknown. */
        default Boolean passengerSeated() {
            return null;
        }

        /** TRUE if "auto-unlock charging port when charging ends" is on, FALSE off, null unknown. */
        default Boolean chargeAutoUnlock() {
            return null;
        }

        /** The driver profile number now on (1 to 5), or null if not steady or not known. */
        default Integer driverProfile() {
            return null;
        }

        /** The sub profile number now on (1 to 3), or null if not steady or not known. */
        default Integer subProfile() {
            return null;
        }

        /** The latest reading in degrees C for Temperature.CABIN or Temperature.OUTSIDE, null unknown. */
        default Float temperature(String where) {
            return null;
        }

        /** The road speed in km/h from the last few seconds, null unknown. */
        default Float speed() {
            return null;
        }

        /** TRUE if sentry mode is on, FALSE off, null unknown. */
        default Boolean sentryOn() {
            return null;
        }

        /** TRUE if the sunshade is open (however little), FALSE closed, null unknown. */
        default Boolean sunshadeOpen() {
            return null;
        }

        /** TRUE locked, FALSE unlocked, null unknown. */
        default Boolean locked() {
            return null;
        }
    }

    public interface Scheduler {
        void schedule(long delayMillis, Runnable task);
    }

    public interface EventLog {
        void log(String message);
    }

    public interface ActionRunner {
        /** Runs the rule's action and returns a short human-readable result. Must not echo secrets. */
        String run(Rule rule) throws Exception;
    }
}
