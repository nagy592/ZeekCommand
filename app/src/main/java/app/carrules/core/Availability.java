package app.carrules.core;

/** Which trigger, condition and action types can actually work on this device right now. */
public final class Availability {
    private Availability() {}

    public static boolean trigger(TriggerType type, Ports.Signals signals) {
        return !type.needsVehicleSignals || signals.available();
    }

    public static boolean action(ActionType type, Ports.Signals signals) {
        return !type.needsCar() || signals.available();
    }

    public static boolean condition(ConditionType type, Ports.Signals signals) {
        return !type.needsVehicleSignals || signals.available();
    }
}
