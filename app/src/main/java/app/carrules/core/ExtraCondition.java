package app.carrules.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** A further ONLY IF on a rule. All of a rule's conditions must pass for it to run. */
public final class ExtraCondition {
    public ConditionType condition;
    public Map<String, String> params;

    public ExtraCondition(ConditionType condition, Map<String, String> params) {
        this.condition = condition;
        this.params = params == null ? new LinkedHashMap<String, String>() : params;
    }
}
