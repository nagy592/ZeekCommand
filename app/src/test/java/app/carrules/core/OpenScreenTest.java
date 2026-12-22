package app.carrules.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OpenScreenTest {
    private Rule openApp() {
        Rule r = Rule.create("open");
        r.action = ActionType.LAUNCH_APP;
        r.actionParams.put("package", "com.example.settings");
        return r;
    }

    @Test
    public void theScreenIsOptional() {
        Rule r = openApp();
        assertNull(RuleValidator.validate(r));
        r.actionParams.put("screen", "com.example.settings.AdasActivity");
        assertNull(RuleValidator.validate(r));
        r.actionParams.put("screen", "  ");
        assertNull(RuleValidator.validate(r));
    }

    @Test
    public void thePackageIsStillRequired() {
        Rule r = openApp();
        r.actionParams.put("package", "");
        assertTrue(RuleValidator.validate(r) != null);
        assertFalse(ActionType.LAUNCH_APP.needsCar());
    }
}
