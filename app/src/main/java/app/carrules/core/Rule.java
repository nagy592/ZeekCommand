package app.carrules.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** One automation: when TRIGGER happens and CONDITION passes, run ACTION (after an optional delay). */
public final class Rule {
    public String id = UUID.randomUUID().toString();
    public String name = "";
    public boolean enabled = true;

    public TriggerType trigger = TriggerType.SERVICE_STARTED;
    public Map<String, String> triggerParams = new LinkedHashMap<String, String>();

    public ConditionType condition = ConditionType.ALWAYS;
    public Map<String, String> conditionParams = new LinkedHashMap<String, String>();

    /** Further ONLY IFs, added with the + button. Every one must pass, as well as the first. */
    public java.util.List<ExtraCondition> extras = new java.util.ArrayList<ExtraCondition>();

    public ActionType action = ActionType.LOG_MESSAGE;
    public Map<String, String> actionParams = new LinkedHashMap<String, String>();

    /**
     * The ELSE of a "parked at a saved place" rule: the same action with other values, run when the car parks
     * somewhere else. Null when there is none.
     */
    public Map<String, String> elseParams = null;

    public int delaySeconds = 0;

    /** Whether a rule with this trigger and action may have an ELSE. */
    public static boolean elseAllowed(TriggerType trigger, ActionType action) {
        return trigger == TriggerType.PLACE_PARKED && action != ActionType.PASSENGER_CLIMATE
                && action != ActionType.SET_DRIVE_MODE;
    }

    /** A copy that runs the ELSE values in place of the action's own. */
    public Rule forElse() {
        Rule r = new Rule();
        r.id = id;
        r.name = name + " (else)";
        r.enabled = enabled;
        r.trigger = trigger;
        r.triggerParams = triggerParams;
        r.condition = condition;
        r.conditionParams = conditionParams;
        r.extras = extras;
        r.action = action;
        r.actionParams = new LinkedHashMap<String, String>(elseParams == null ? actionParams : elseParams);
        r.delaySeconds = delaySeconds;
        return r;
    }

    public static Rule create(String name) {
        Rule r = new Rule();
        r.name = name;
        return r;
    }
}
