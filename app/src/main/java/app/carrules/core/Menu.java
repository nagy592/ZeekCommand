package app.carrules.core;

/**
 * The first step of the two-step pickers: a short list of subjects for WHEN and of categories for THEN.
 * The second step offers what belongs to the one tapped.
 */
public final class Menu {
    private Menu() {}

    public enum When {
        PASSENGER("PASSENGER", TriggerType.PASSENGER_SEATED, TriggerType.PASSENGER_LEFT),
        PROFILE("PROFILE", TriggerType.PROFILE_SWITCHED, TriggerType.SUBPROFILE_SELECTED),
        PARK("PARK", TriggerType.GEAR_PARK, TriggerType.GEAR_LEFT_PARK),
        DRIVE("DRIVE", TriggerType.GEAR_DRIVE, TriggerType.GEAR_REVERSE),
        CHARGING("CHARGING", TriggerType.CHARGING_STARTED, TriggerType.CHARGING_STOPPED,
                TriggerType.CHARGING_FINISHED),
        LOCATION("LOCATION", TriggerType.PLACE_ARRIVED, TriggerType.PLACE_LEFT, TriggerType.PLACE_PARKED,
                TriggerType.PLACE_PARKED_AWAY),
        CABIN("CABIN MODE", TriggerType.CAMPING_ON, TriggerType.CAMPING_OFF, TriggerType.PET_ON,
                TriggerType.PET_OFF),
        DOORS("DOORS", TriggerType.DOOR_OPENED, TriggerType.DOOR_CLOSED, TriggerType.CAR_LOCKED,
                TriggerType.CAR_UNLOCKED),
        WINDOWS("WINDOWS", TriggerType.WINDOW_OPENED, TriggerType.WINDOW_CLOSED),
        SUNSHADE("SUNSHADE", TriggerType.SUNSHADE_OPENED, TriggerType.SUNSHADE_CLOSED),
        TEMPERATURE("TEMPERATURE", TriggerType.TEMP_ABOVE, TriggerType.TEMP_BELOW),
        SPEED("SPEED", TriggerType.SPEED_ABOVE, TriggerType.SPEED_BELOW),
        START("START UP", TriggerType.BOOT_COMPLETED, TriggerType.SERVICE_STARTED, TriggerType.SCREEN_ON,
                TriggerType.POWER_CONNECTED),
        TIME("AT TIME", TriggerType.TIME_OF_DAY),
        ONLINE("ONLINE", TriggerType.NETWORK_CONNECTED);

        public final String label;
        private final TriggerType[] choices;

        When(String label, TriggerType... choices) {
            this.label = label;
            this.choices = choices;
        }

        public TriggerType[] choices() {
            return choices.clone();
        }

        public static When of(TriggerType type) {
            for (When group : values()) {
                for (TriggerType t : group.choices) {
                    if (t == type) return group;
                }
            }
            return null;
        }
    }

    public enum Then {
        COMFORT("COMFORT", ActionType.PASSENGER_CLIMATE, ActionType.PASSENGER_SEAT, ActionType.TAILGATE,
                ActionType.WINDOWS,
                ActionType.SUNSHADE, ActionType.BLIND_AUTO_CLOSE),
        DRIVING("DRIVING", ActionType.SET_DRIVE_MODE, ActionType.REGEN, ActionType.ONE_PEDAL,
                ActionType.SET_PROFILE),
        ENTERTAINMENT("ENTERTAINMENT", ActionType.LAUNCH_APP, ActionType.SET_VOLUME),
        DATA("DATA", ActionType.NOTIFY, ActionType.WEBHOOK, ActionType.LOG_MESSAGE),
        LIGHTING("LIGHTING"),
        LOCKS("LOCKS & SECURITY", ActionType.CHARGE_UNLOCK, ActionType.AWAY_LOCK,
                ActionType.SENTRY),
        RULES("RULES", ActionType.RULE_SWITCH);

        public final String label;
        private final ActionType[] choices;

        Then(String label, ActionType... choices) {
            this.label = label;
            this.choices = choices;
        }

        public ActionType[] choices() {
            return choices.clone();
        }

        public static Then of(ActionType type) {
            for (Then group : values()) {
                for (ActionType a : group.choices) {
                    if (a == type) return group;
                }
            }
            return null;
        }
    }
}
