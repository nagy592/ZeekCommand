package app.carrules;

import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import app.carrules.core.PlaceTracker;
import app.carrules.core.Places;
import app.carrules.core.Rule;
import app.carrules.core.RuleEngine;
import app.carrules.core.TriggerEvent;
import java.util.ArrayList;
import java.util.List;

/** Follows the position, but only while a location rule is switched on, and fires those rules. */
final class PlaceWatcher implements LocationListener {
    private static final long EVERY_MS = 5000L;

    private final Context context;
    private final RuleEngine engine;
    private final PlaceTracker tracker = new PlaceTracker();
    private Location latest;
    private boolean listening;
    private boolean warned;

    PlaceWatcher(Context context, RuleEngine engine) {
        this.context = context;
        this.engine = engine;
    }

    static boolean permitted(Context context) {
        return context.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")
                == PackageManager.PERMISSION_GRANTED;
    }

    /** True if the position may also be read while the app is not on screen. */
    static boolean permittedAlways(Context context) {
        if (android.os.Build.VERSION.SDK_INT < 29) return permitted(context);
        return context.checkSelfPermission("android.permission.ACCESS_BACKGROUND_LOCATION")
                == PackageManager.PERMISSION_GRANTED;
    }

    /** The newest position the head unit already has, or null. */
    static Location lastKnown(Context context) {
        if (!permitted(context)) return null;
        Location best = null;
        try {
            LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            for (String provider : manager.getAllProviders()) {
                Location found = manager.getLastKnownLocation(provider);
                if (found != null && (best == null || found.getTime() > best.getTime())) best = found;
            }
        } catch (RuntimeException ignored) {
            // No position to be had.
        }
        return best;
    }

    private List<Rule> placeRules() {
        List<Rule> out = new ArrayList<Rule>();
        for (Rule rule : new RuleStore(context).load()) {
            if (!Places.isPlaceTrigger(rule.trigger)) continue;
            if (rule.enabled) out.add(rule);
            else tracker.forget(rule.id);
        }
        return out;
    }

    /** Starts or stops following the position to match the rules, then checks them. */
    void refresh() {
        boolean wanted = !placeRules().isEmpty();
        if (wanted && !listening) start();
        if (!wanted && listening) stop();
        evaluate();
    }

    private void start() {
        if (!permitted(context)) {
            if (!warned) AppGraph.log(context).log("Location rules are waiting: location is not allowed.");
            warned = true;
            return;
        }
        LocationManager manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        for (String provider : new String[] {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                if (!manager.getAllProviders().contains(provider)) continue;
                manager.requestLocationUpdates(provider, EVERY_MS, 0f, this, Looper.getMainLooper());
                listening = true;
            } catch (RuntimeException e) {
                AppGraph.log(context).log("Location unavailable from " + provider + ": " + e.getMessage());
            }
        }
        if (latest == null) latest = lastKnown(context);
    }

    void stop() {
        if (!listening) return;
        listening = false;
        latest = null;
        try {
            ((LocationManager) context.getSystemService(Context.LOCATION_SERVICE)).removeUpdates(this);
        } catch (RuntimeException ignored) {
            // Already removed.
        }
    }

    /** Fires whichever location rules the latest position and gear call for. */
    void evaluate() {
        if (latest == null) return;
        for (Rule rule : placeRules()) {
            float accuracy = latest.hasAccuracy() ? latest.getAccuracy() : 0f;
            if (tracker.update(rule, latest.getLatitude(), latest.getLongitude(), accuracy,
                    CarLink.get(context).gearState())) {
                engine.handle(TriggerEvent.place(rule.trigger, rule.id));
            }
            if (rule.elseParams != null && tracker.updateElse(rule, latest.getLatitude(), latest.getLongitude(),
                    accuracy, CarLink.get(context).gearState())) {
                engine.handleElse(rule.id);
            }
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        latest = location;
        evaluate();
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {}

    @Override
    public void onProviderDisabled(String provider) {}
}
