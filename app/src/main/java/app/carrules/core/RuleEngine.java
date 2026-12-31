package app.carrules.core;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Matches incoming events against the saved rules, checks conditions and hands actions to the scheduler.
 * Contains no Android code. Conditions that cannot be evaluated block the action (fail safe).
 */
public final class RuleEngine {
    private final Supplier<List<Rule>> rules;
    private final Ports.ActionRunner runner;
    private final Ports.Signals signals;
    private final Ports.EventLog log;
    private final Ports.Clock clock;
    private final Ports.Scheduler scheduler;

    private final Map<String, LocalDateTime> lastRun = new HashMap<String, LocalDateTime>();
    private final Map<String, String> lastKey = new HashMap<String, String>();
    private final Temperature.Latch temperatureLatch = new Temperature.Latch();
    private final Speed.Latch speedLatch = new Speed.Latch();

    public RuleEngine(Supplier<List<Rule>> rules, Ports.ActionRunner runner, Ports.Signals signals,
                      Ports.EventLog log, Ports.Clock clock, Ports.Scheduler scheduler) {
        this.rules = rules;
        this.runner = runner;
        this.signals = signals;
        this.log = log;
        this.clock = clock;
        this.scheduler = scheduler;
    }

    /** Returns how many rules were started by this event. */
    public synchronized int handle(TriggerEvent event) {
        int started = 0;
        if (event.type == TriggerType.CAR_LOCKED) speedLatch.newJourney();
        for (Rule rule : rules.get()) {
            if (!rule.enabled || rule.trigger != event.type) continue;
            if (!triggerMatches(rule, event)) continue;

            if (event.key != null) {
                if (event.key.equals(lastKey.get(rule.id))) continue;
                lastKey.put(rule.id, event.key);
            }

            String blocked = checkCondition(rule, rule.condition, rule.conditionParams);
            for (int i = 0; blocked == null && i < rule.extras.size(); i++) {
                blocked = checkCondition(rule, rule.extras.get(i).condition, rule.extras.get(i).params);
            }
            if (blocked != null) {
                log.log("Rule \"" + rule.name + "\" skipped: " + blocked);
                continue;
            }

            lastRun.put(rule.id, clock.now());
            started++;
            final Rule snapshot = rule;
            final String reason = event.type.label;
            scheduler.schedule(Math.max(0, rule.delaySeconds) * 1000L, new Runnable() {
                @Override
                public void run() {
                    execute(snapshot, reason);
                }
            });
        }
        return started;
    }

    /**
     * The car has parked somewhere else: runs the ELSE of a "parked at a saved place" rule, if it has one.
     * The ONLY IF conditions apply to it as well. Returns how many rules were started.
     */
    public synchronized int handleElse(String ruleId) {
        for (Rule rule : rules.get()) {
            if (!rule.id.equals(ruleId) || !rule.enabled || rule.elseParams == null) continue;
            if (!Rule.elseAllowed(rule.trigger, rule.action)) continue;
            String blocked = checkCondition(rule, rule.condition, rule.conditionParams);
            for (int i = 0; blocked == null && i < rule.extras.size(); i++) {
                blocked = checkCondition(rule, rule.extras.get(i).condition, rule.extras.get(i).params);
            }
            if (blocked != null) {
                log.log("Rule \"" + rule.name + "\" (else) skipped: " + blocked);
                return 0;
            }
            lastRun.put(rule.id, clock.now());
            final Rule other = rule.forElse();
            scheduler.schedule(Math.max(0, rule.delaySeconds) * 1000L, new Runnable() {
                @Override
                public void run() {
                    execute(other, "parked somewhere else");
                }
            });
            return 1;
        }
        return 0;
    }

    /** Runs a rule's action immediately, ignoring its trigger and condition. Used by the Test button. */
    public void runNow(final Rule rule) {
        scheduler.schedule(0, new Runnable() {
            @Override
            public void run() {
                execute(rule, "manual test");
            }
        });
    }

    private void execute(Rule rule, String reason) {
        try {
            String result = runner.run(rule);
            log.log("Rule \"" + rule.name + "\" ran (" + reason + "): " + rule.action.label + " -> " + result);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.log("Rule \"" + rule.name + "\" FAILED (" + reason + "): " + msg);
        }
    }

    private boolean triggerMatches(Rule rule, TriggerEvent event) {
        if (rule.trigger == TriggerType.TEMP_ABOVE || rule.trigger == TriggerType.TEMP_BELOW) {
            String want = rule.triggerParams.get("where");
            if (want == null || !want.trim().equalsIgnoreCase(Temperature.where(event.value))) return false;
            Float now = Temperature.reading(event.value);
            int degrees;
            try {
                degrees = Integer.parseInt(rule.triggerParams.get("degrees").trim());
            } catch (NumberFormatException | NullPointerException e) {
                return false;
            }
            return Temperature.valid(now) && temperatureLatch.fire(rule.id,
                    rule.trigger == TriggerType.TEMP_ABOVE, degrees, now);
        }
        if (rule.trigger == TriggerType.SPEED_ABOVE || rule.trigger == TriggerType.SPEED_BELOW) {
            Float now = Speed.reading(event.value);
            int kmh;
            try {
                kmh = Integer.parseInt(rule.triggerParams.get("kmh").trim());
            } catch (NumberFormatException | NullPointerException e) {
                return false;
            }
            boolean above = rule.trigger == TriggerType.SPEED_ABOVE;
            float resetAt = Speed.resetAt(above, kmh,
                    rule.triggerParams.get(above ? Speed.RESET_BELOW : Speed.RESET_ABOVE));
            return Speed.valid(now) && speedLatch.fire(rule.id, above, kmh,
                    Speed.isJourney(rule.triggerParams.get("again")), resetAt, now);
        }
        if (rule.trigger == TriggerType.TIME_OF_DAY) {
            String want = rule.triggerParams.get("time");
            return want != null && want.trim().equals(event.value);
        }
        if (Places.isPlaceTrigger(rule.trigger)) return rule.id.equals(event.value);
        if (rule.trigger == TriggerType.PASSENGER_SEATED || rule.trigger == TriggerType.PASSENGER_LEFT) {
            // An event without a seat is the front passenger, as is a rule saved before seats existed.
            return Seats.normalise(rule.triggerParams.get("seat")).equalsIgnoreCase(Seats.normalise(event.value));
        }
        if (rule.trigger == TriggerType.PROFILE_SWITCHED || rule.trigger == TriggerType.SUBPROFILE_SELECTED) {
            String want = rule.triggerParams.get(rule.trigger == TriggerType.PROFILE_SWITCHED ? "profile" : "sub");
            return Profiles.isAny(want) || want.trim().equals(event.value);
        }
        if (rule.trigger == TriggerType.DOOR_OPENED || rule.trigger == TriggerType.DOOR_CLOSED) {
            String want = rule.triggerParams.get("door");
            return want != null && want.trim().equalsIgnoreCase(event.value);
        }
        if (rule.trigger == TriggerType.WINDOW_OPENED || rule.trigger == TriggerType.WINDOW_CLOSED) {
            String want = rule.triggerParams.get("win");
            return want != null && want.trim().equalsIgnoreCase(event.value);
        }
        return true;
    }

    /** Returns null if the condition passes, otherwise the reason the rule is skipped. */
    private String checkCondition(Rule rule, ConditionType condition, Map<String, String> params) {
        switch (condition) {
            case ALWAYS:
                return null;
            case TIME_WINDOW:
                return checkTimeWindow(params);
            case ONLY_IF_PARKED:
                Boolean parked = signals.isParked();
                if (parked == null) return "parked state unknown (vehicle signals not available)";
                return parked ? null : "car is not parked";
            case COOLDOWN:
                return checkCooldown(rule, params);
            case DOOR_IS_OPEN:
            case DOOR_IS_CLOSED:
                return checkDoor(condition, params);
            case WINDOW_IS_OPEN:
            case WINDOW_IS_CLOSED:
                return checkWindow(condition, params);
            case CAR_IS_LOCKED:
            case CAR_IS_UNLOCKED:
                Boolean locked = signals.locked();
                if (locked == null) return "lock state unknown (vehicle signals not available)";
                boolean wantLocked = condition == ConditionType.CAR_IS_LOCKED;
                return locked == wantLocked ? null : (locked ? "car is locked" : "car is unlocked");
            case PASSENGER_IN:
            case PASSENGER_OUT:
                String seat = Seats.normalise(params == null ? null : params.get("seat"));
                Boolean seated = signals.seatOccupied(seat);
                String who = seat.toLowerCase(java.util.Locale.ROOT) + " seat";
                if (seated == null) return who + " unknown (vehicle signals not available)";
                boolean wantIn = condition == ConditionType.PASSENGER_IN;
                return seated == wantIn ? null : (seated ? "someone is in the " + who : "nobody is in the " + who);
            case PROFILE_IS:
            case SUBPROFILE_IS:
                return checkProfile(condition, params);
            case CHARGE_UNLOCK_ON:
            case CHARGE_UNLOCK_OFF:
                Boolean autoUnlock = signals.chargeAutoUnlock();
                if (autoUnlock == null) return "charge-port auto-unlock setting unknown (vehicle signals not available)";
                boolean wantOn = condition == ConditionType.CHARGE_UNLOCK_ON;
                return autoUnlock == wantOn ? null : (autoUnlock ? "charge-port auto-unlock is on" : "charge-port auto-unlock is off");
            case SUNSHADE: {
                Boolean shadeOpen = signals.sunshadeOpen();
                if (shadeOpen == null) return "sunshade position unknown (vehicle signals not available)";
                boolean wantShadeOpen = "Open".equalsIgnoreCase(param(params, "state"));
                return shadeOpen == wantShadeOpen ? null : (shadeOpen ? "the sunshade is open" : "the sunshade is closed");
            }
            case TEMPERATURE: {
                String where = param(params, "where");
                if (where.isEmpty()) where = Temperature.CABIN;
                Float now = signals.temperature(where);
                String place = where.toLowerCase(java.util.Locale.ROOT);
                if (!Temperature.valid(now)) return place + " temperature unknown (vehicle signals not available)";
                int degrees;
                try {
                    degrees = Integer.parseInt(param(params, "degrees"));
                } catch (NumberFormatException e) {
                    return "the temperature is not set up correctly";
                }
                boolean above = !"Below".equalsIgnoreCase(param(params, "is"));
                boolean ok = above ? now > degrees : now < degrees;
                return ok ? null : place + " temperature is " + now + "\u00b0C";
            }
            case SPEED: {
                Float speed = signals.speed();
                if (!Speed.valid(speed)) return "speed unknown (vehicle signals not available)";
                int kmh;
                try {
                    kmh = Integer.parseInt(param(params, "kmh"));
                } catch (NumberFormatException e) {
                    return "the speed is not set up correctly";
                }
                boolean faster = !"Below".equalsIgnoreCase(param(params, "is"));
                boolean ok = faster ? speed > kmh : speed < kmh;
                return ok ? null : "speed is " + Math.round(speed) + " km/h";
            }
            case SENTRY: {
                Boolean sentry = signals.sentryOn();
                if (sentry == null) return "sentry mode unknown (vehicle signals not available)";
                boolean wantSentry = !"Off".equalsIgnoreCase(param(params, "state"));
                return sentry == wantSentry ? null : (sentry ? "sentry mode is on" : "sentry mode is off");
            }
            case RULE_STATE:
                return checkRuleState(params);
            default:
                return "unknown condition";
        }
    }

    private static String param(Map<String, String> params, String key) {
        String v = params == null ? null : params.get(key);
        return v == null ? "" : v.trim();
    }

    private String checkRuleState(Map<String, String> params) {
        String id = params == null ? null : params.get("rule");
        if (id == null || id.trim().isEmpty()) return "the rule to check is not picked";
        boolean wantOn = !"Off".equalsIgnoreCase(params.get("state") == null ? "" : params.get("state").trim());
        for (Rule other : rules.get()) {
            if (!other.id.equals(id.trim())) continue;
            if (other.enabled == wantOn) return null;
            return "rule \"" + other.name + "\" is " + (other.enabled ? "on" : "off");
        }
        return "the rule to check no longer exists";
    }

    private String checkProfile(ConditionType condition, Map<String, String> params) {
        boolean main = condition == ConditionType.PROFILE_IS;
        String what = main ? "driver profile" : "sub profile";
        Integer want = Profiles.number(params == null ? null : params.get(main ? "profile" : "sub"));
        if (want == null) return what + " is not set up correctly";
        Integer now = main ? signals.driverProfile() : signals.subProfile();
        if (now == null) return what + " unknown (not steady, or vehicle signals not available)";
        return now.equals(want) ? null : what + " " + now + " is on";
    }

    private String checkWindow(ConditionType condition, Map<String, String> params) {
        Windows.Window window = Windows.Window.from(params.get("win"));
        if (window == null) return "window is not set up correctly";
        Boolean open = signals.windowOpen(window.label);
        if (open == null) return "window state unknown (vehicle signals not available)";
        boolean wantOpen = condition == ConditionType.WINDOW_IS_OPEN;
        if (open == wantOpen) return null;
        if (window == Windows.Window.ALL) return open ? "a window is open" : "all windows are closed";
        return "the " + window.label.toLowerCase(java.util.Locale.ROOT) + " window is " + (open ? "open" : "closed");
    }

    private String checkDoor(ConditionType condition, Map<String, String> params) {
        DoorTracker.Door door = DoorTracker.Door.from(params.get("door"));
        if (door == null) return "door is not set up correctly";
        Boolean open = signals.doorOpen(door.label);
        if (open == null) return "door state unknown (vehicle signals not available)";
        boolean wantOpen = condition == ConditionType.DOOR_IS_OPEN;
        return open == wantOpen ? null : DoorTracker.describe(door, open);
    }

    private String checkTimeWindow(Map<String, String> params) {
        try {
            LocalTime start = LocalTime.parse(params.get("start").trim());
            LocalTime end = LocalTime.parse(params.get("end").trim());
            LocalTime now = clock.now().toLocalTime();
            boolean inside;
            if (start.equals(end)) {
                inside = true;
            } else if (start.isBefore(end)) {
                inside = !now.isBefore(start) && now.isBefore(end);
            } else {
                inside = !now.isBefore(start) || now.isBefore(end);
            }
            return inside ? null : "outside " + start + "-" + end;
        } catch (DateTimeParseException | NullPointerException e) {
            return "time window is not set up correctly";
        }
    }

    private String checkCooldown(Rule rule, Map<String, String> params) {
        int minutes;
        try {
            minutes = Integer.parseInt(params.get("minutes").trim());
        } catch (NumberFormatException | NullPointerException e) {
            return "cooldown is not set up correctly";
        }
        LocalDateTime last = lastRun.get(rule.id);
        if (last == null) return null;
        long elapsed = Duration.between(last, clock.now()).toMinutes();
        return elapsed < minutes ? "ran " + elapsed + " min ago (cooldown " + minutes + " min)" : null;
    }
}
