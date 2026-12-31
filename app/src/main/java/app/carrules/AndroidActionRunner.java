package app.carrules;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import app.carrules.core.DriveMode;
import app.carrules.core.PassengerClimate;
import app.carrules.core.Ports;
import app.carrules.core.Rule;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

/** Carries out actions on the head unit. Results never include the full web address, which may contain a secret. */
final class AndroidActionRunner implements Ports.ActionRunner {
    static final String CHANNEL_ACTIONS = "rule_actions";

    private final Context context;

    AndroidActionRunner(Context context) {
        this.context = context.getApplicationContext();
        NotificationManager nm = this.context.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL_ACTIONS, "Rule notifications", NotificationManager.IMPORTANCE_DEFAULT));
    }

    @Override
    public String run(Rule rule) throws Exception {
        Map<String, String> p = rule.actionParams;
        switch (rule.action) {
            case LOG_MESSAGE:
                return "\"" + p.get("message") + "\"";
            case NOTIFY:
                return notifyUser(p);
            case LAUNCH_APP:
                return launchApp(p.get("package").trim(), p.get("screen"));
            case SET_VOLUME:
                return setVolume(Integer.parseInt(p.get("percent").trim()));
            case WEBHOOK:
                return webhook(p);
            case SET_DRIVE_MODE:
                return setDriveMode(p.get("mode"));
            case TAILGATE:
                return CarLink.get(context).setTailgate(Integer.parseInt(p.get("percent").trim()));
            case WINDOWS:
                return CarLink.get(context).setWindows(p.get("window"), Integer.parseInt(p.get("percent").trim()));
            case CHARGE_UNLOCK:
                return CarLink.get(context).setChargeUnlock(p.get("state"));
            case SET_PROFILE:
                return CarLink.get(context).setProfile(p.get("profile"), p.get("sub"));
            case SUNSHADE:
                return CarLink.get(context).setSunshade(Integer.parseInt(p.get("percent").trim()));
            case REGEN:
                return CarLink.get(context).setRegen(p.get("level"));
            case PASSENGER_SEAT:
                return CarLink.get(context).setPassengerPreset(p.get("preset"));
            case BLIND_AUTO_CLOSE:
                return CarLink.get(context).setBlindWithWindows(p.get("state"));
            case SENTRY:
                return CarLink.get(context).setSentry(p.get("state"));
            case AWAY_LOCK:
                return CarLink.get(context).setAwayLock(p.get("state"));
            case ONE_PEDAL:
                return CarLink.get(context).setOnePedal(p.get("state"));
            case RULE_SWITCH:
                return switchRule(rule, p.get("rules"), p.get("state"));
            case PASSENGER_CLIMATE:
                return CarLink.get(context).applyPassengerForRule(passengerSettings(p),
                        PassengerClimate.Part.from(p.get("who")));
            default:
                throw new IllegalStateException("Unknown action");
        }
    }

    /** Turns the picked rules on, off or each the other way round, as tapping their tiles would. */
    private String switchRule(Rule self, String ids, String state) {
        if (ids == null || ids.trim().isEmpty()) throw new IllegalStateException("No rules picked.");
        boolean toggle = "Toggle".equalsIgnoreCase(state == null ? "" : state.trim());
        boolean wantOn = !"Off".equalsIgnoreCase(state == null ? "" : state.trim());
        RuleStore store = new RuleStore(context);
        StringBuilder done = new StringBuilder();
        int missing = 0;
        for (String id : ids.split(",")) {
            if (id.trim().isEmpty()) continue;
            Rule target = store.find(id.trim());
            if (target == null) {
                missing++;
                continue;
            }
            boolean on = toggle ? !target.enabled : wantOn;
            if (target.enabled != on) {
                target.enabled = on;
                store.upsert(target);
            }
            if (done.length() > 0) done.append(", ");
            done.append('"').append(target.name).append("\" ").append(on ? "on" : "off");
        }
        if (done.length() == 0) throw new IllegalStateException("None of the picked rules exist any more.");
        return done + (missing > 0 ? " (" + missing + " picked rule(s) no longer exist)" : "");
    }

    private Map<PassengerClimate.Item, Number> passengerSettings(Map<String, String> p) {
        String saved = p.get("saved");
        // A rule made before settings were kept in the rule uses the app-wide set.
        return saved == null ? ClimateStore.load(context) : PassengerClimate.decode(saved);
    }

    private String notifyUser(Map<String, String> p) {
        String title = p.get("title");
        if (title == null || title.trim().isEmpty()) title = "ZeekCommand";
        Notification n = new Notification.Builder(context, CHANNEL_ACTIONS)
                .setContentTitle(title)
                .setContentText(p.get("text"))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        nm.notify((int) (System.currentTimeMillis() & 0x7fffffff), n);
        return "notification requested (needs the notification permission on Android 13+)";
    }

    private String launchApp(String packageName, String screen) {
        if (screen != null && !screen.trim().isEmpty()) {
            // A particular screen of the app, found with the probe's SCREENS button.
            Intent direct = new Intent(Intent.ACTION_MAIN)
                    .setClassName(packageName, screen.trim())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                context.startActivity(direct);
                return "screen requested (the car may refuse screens it does not share)";
            } catch (RuntimeException e) {
                throw new IllegalStateException("Could not open that screen: " + e.getClass().getSimpleName()
                        + ". The car may not allow other apps to open it.");
            }
        }
        Intent intent = context.getPackageManager().getLaunchIntentForPackage(packageName);
        if (intent == null) {
            // Some head unit apps only have a car-style launcher entry.
            Intent car = new Intent(Intent.ACTION_MAIN).addCategory(AppPicker.CAR_LAUNCHER).setPackage(packageName);
            if (car.resolveActivity(context.getPackageManager()) != null) intent = car;
        }
        if (intent == null) throw new IllegalStateException("App not installed: " + packageName);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
        return "start requested (Android may block launches from the background)";
    }

    private String setVolume(int percent) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int index = Math.round(percent * max / 100f);
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0);
        return "media volume " + index + "/" + max;
    }

    private String setDriveMode(String label) throws Exception {
        DriveMode mode = DriveMode.fromLabel(label);
        if (DriveMode.LAST_USED.equals(label)) {
            mode = CarLink.get(context).lastDriveMode();
            if (mode == null) {
                throw new IllegalStateException("No drive mode remembered yet. Drive once, then park.");
            }
        }
        if (mode == null) throw new IllegalArgumentException("Unknown drive mode: " + label);
        return CarLink.get(context).setDriveMode(mode);
    }

    private String webhook(Map<String, String> p) throws IOException {
        String address = p.get("url").trim();
        if (!address.startsWith("http://") && !address.startsWith("https://")) {
            throw new IllegalArgumentException("Address must start with http:// or https://");
        }
        URL url = new URL(address);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false);
            boolean post = "POST".equals(p.get("method"));
            connection.setRequestMethod(post ? "POST" : "GET");
            if (post) {
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(0);
            }
            int code = connection.getResponseCode();
            if (code >= 400) throw new IOException("HTTP " + code + " from " + url.getHost());
            return "HTTP " + code + " from " + url.getHost();
        } finally {
            connection.disconnect();
        }
    }
}
