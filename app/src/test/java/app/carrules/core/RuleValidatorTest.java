package app.carrules.core;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RuleValidatorTest {

    private Rule webhookRule(String url) {
        Rule r = Rule.create("hook");
        r.action = ActionType.WEBHOOK;
        r.actionParams.put("url", url);
        r.actionParams.put("method", "POST");
        return r;
    }

    @Test
    public void acceptsValidWebhook() {
        assertNull(RuleValidator.validate(webhookRule("http://homeassistant.local:8123/api/webhook/abc")));
    }

    @Test
    public void rejectsNonHttpAddress() {
        assertNotNull(RuleValidator.validate(webhookRule("ftp://example.com/x")));
        assertNotNull(RuleValidator.validate(webhookRule("http://exa mple.com")));
        assertNotNull(RuleValidator.validate(webhookRule("")));
    }

    @Test
    public void rejectsBlankName() {
        Rule r = Rule.create("   ");
        r.actionParams.put("message", "hi");
        assertNotNull(RuleValidator.validate(r));
    }

    @Test
    public void checksVolumeRange() {
        Rule r = Rule.create("vol");
        r.action = ActionType.SET_VOLUME;
        r.actionParams.put("percent", "150");
        assertTrue(RuleValidator.validate(r).contains("between 0 and 100"));
        r.actionParams.put("percent", "40");
        assertNull(RuleValidator.validate(r));
        r.actionParams.put("percent", "abc");
        assertNotNull(RuleValidator.validate(r));
    }

    @Test
    public void checksTimeFormat() {
        Rule r = Rule.create("time");
        r.trigger = TriggerType.TIME_OF_DAY;
        r.actionParams.put("message", "x");
        r.triggerParams.put("time", "7:5");
        assertNotNull(RuleValidator.validate(r));
        r.triggerParams.put("time", "07:05");
        assertNull(RuleValidator.validate(r));
        r.triggerParams.put("time", "24:00");
        assertNotNull(RuleValidator.validate(r));
    }

    @Test
    public void checksDelayRange() {
        Rule r = Rule.create("delay");
        r.actionParams.put("message", "x");
        r.delaySeconds = -1;
        assertNotNull(RuleValidator.validate(r));
        r.delaySeconds = 3601;
        assertNotNull(RuleValidator.validate(r));
        r.delaySeconds = 60;
        assertNull(RuleValidator.validate(r));
    }
}
