package app.carrules;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import app.carrules.core.ChargeTracker;
import app.carrules.core.GearTracker;
import app.carrules.core.ModeTracker;
import app.carrules.core.RuleEngine;
import app.carrules.core.Seats;
import app.carrules.core.TriggerEvent;
import app.carrules.core.TriggerType;
import java.time.LocalDateTime;

/** Keeps running in the background, turns Android events into triggers and passes them to the rule engine. */
public class AutomationService extends Service implements CarLink.Listener {
    static final String EXTRA_FROM_BOOT = "from_boot";
    private static final String CHANNEL_SERVICE = "service";
    private static final long NETWORK_QUIET_MS = 10000L;

    private static final String PREFS = "zeekcontrol_service";
    private static final String KEY_STOPPED = "stopped_by_user";

    private static volatile boolean running;
    private static AutomationService instance;

    static boolean isRunning() {
        return running;
    }

    /** Remembers that STOP was pressed, so that nothing starts the service again behind the user's back. */
    static void setStoppedByUser(Context context, boolean stopped) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_STOPPED, stopped).apply();
    }

    /** True if the service ought to be running now. */
    static boolean wanted(Context context) {
        if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_STOPPED, false)) return false;
        return new RuleStore(context).autostart();
    }

    /** Starts the service if it is wanted and not running. {@code fromBoot} also fires the boot trigger. */
    static void ensureRunning(Context context, boolean fromBoot) {
        if (!wanted(context)) return;
        if (running && !fromBoot) return;
        Intent start = new Intent(context, AutomationService.class);
        start.putExtra(EXTRA_FROM_BOOT, fromBoot);
        try {
            context.startForegroundService(start);
        } catch (RuntimeException e) {
            AppGraph.log(context).log("Could not start the service: " + e.getMessage());
        }
    }

    /** A rule was saved, deleted or switched: start or stop following the position. Call on the main thread. */
    static void rulesChanged() {
        if (instance != null && instance.places != null) instance.places.refresh();
    }

    /** Redraws the floating button after a setting or permission changed. Call on the main thread. */
    static void refreshButton() {
        if (instance != null) instance.button.refresh();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private RuleEngine engine;
    private FileEventLog log;
    private boolean announced;
    private boolean bootAnnounced;
    private FloatingButton button;
    private PlaceWatcher places;
    private CarLink car;
    private final GearTracker gears = new GearTracker();
    private final java.util.Map<String, Boolean> seats = new java.util.HashMap<String, Boolean>();
    private final ChargeTracker charge = new ChargeTracker();
    private final ModeTracker camping = new ModeTracker(TriggerType.CAMPING_ON, TriggerType.CAMPING_OFF);
    private final ModeTracker pet = new ModeTracker(TriggerType.PET_ON, TriggerType.PET_OFF);
    private BroadcastReceiver receiver;
    private ConnectivityManager.NetworkCallback networkCallback;
    private long lastNetworkEvent;
    private String internetKind = "";

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            engine.handle(TriggerEvent.time(LocalDateTime.now()));
            button.showIfMissing();
            places.refresh();
            scheduleTick();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        log = AppGraph.log(this);
        engine = AppGraph.engine(this);

        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                CHANNEL_SERVICE, "Automation service", NotificationManager.IMPORTANCE_LOW));
        Notification notification = new Notification.Builder(this, CHANNEL_SERVICE)
                .setContentTitle("ZeekCommand is running")
                .setContentText("Watching for triggers")
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, notification);
        }

        running = true;
        places = new PlaceWatcher(this, engine);
        registerReceivers();
        registerNetwork();
        scheduleTick();
        button = new FloatingButton(this);
        button.refresh();
        instance = this;
        car = CarLink.get(this);
        car.addListener(this);
        carChanged();
        places.refresh();
        log.log("Service started");
        String wifi = HomeWifi.offer(this);
        if (wifi != null) log.log("Saved Wi-Fi: " + wifi);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // The restart check or the app itself may have started the service just before the boot message.
        if (!bootAnnounced && intent != null && intent.getBooleanExtra(EXTRA_FROM_BOOT, false)) {
            bootAnnounced = true;
            engine.handle(TriggerEvent.of(TriggerType.BOOT_COMPLETED));
        }
        if (!announced) {
            announced = true;
            engine.handle(TriggerEvent.of(TriggerType.SERVICE_STARTED));
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        instance = null;
        car.removeListener(this);
        places.stop();
        button.hide();
        handler.removeCallbacks(tick);
        try {
            if (receiver != null) unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // Already unregistered.
        }
        if (networkCallback != null) {
            try {
                getSystemService(ConnectivityManager.class).unregisterNetworkCallback(networkCallback);
            } catch (RuntimeException ignored) {
                // Already unregistered.
            }
        }
        log.log("Service stopped");
        super.onDestroy();
    }

    @Override
    public void carChanged() {
        TriggerType change = gears.update(car.gearState());
        if (gears.leftPark()) engine.handle(TriggerEvent.of(TriggerType.GEAR_LEFT_PARK));
        if (change != null) engine.handle(TriggerEvent.of(change));

        TriggerType charging = charge.update(car.plugState());
        if (charging != null) engine.handle(TriggerEvent.of(charging));
        if (charge.finished()) engine.handle(TriggerEvent.of(TriggerType.CHARGING_FINISHED));
        TriggerType mode = camping.update(car.campingState());
        if (mode != null) engine.handle(TriggerEvent.of(mode));
        mode = pet.update(car.petState());
        if (mode != null) engine.handle(TriggerEvent.of(mode));
        // Doors and the central lock were read by the car link; its events are handed over here.
        for (TriggerEvent doorEvent : car.takeDoorEvents()) engine.handle(doorEvent);
        // Parking at, or away from, a saved place depends on the gear.
        places.evaluate();

        for (String seat : Seats.ALL) {
            Boolean seated = car.seatOccupied(seat);
            if (seated == null) continue;
            // The first reading is only the starting point.
            Boolean before = seats.get(seat);
            if (before != null && !before.equals(seated)) {
                engine.handle(TriggerEvent.seat(
                        seated ? TriggerType.PASSENGER_SEATED : TriggerType.PASSENGER_LEFT, seat));
            }
            seats.put(seat, seated);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Day and night switch the button's colours; a new screen size may have moved it off screen.
        button.refresh();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void registerReceivers() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    // In case the head unit dropped the saved network while it was asleep.
                    HomeWifi.offer(context);
                    engine.handle(TriggerEvent.of(TriggerType.SCREEN_ON));
                } else if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
                    engine.handle(TriggerEvent.of(TriggerType.POWER_CONNECTED));
                }
            }
        };
        registerReceiver(receiver, filter);
    }

    private void registerNetwork() {
        // Registering delivers the current network straight away; ignore that first callback.
        lastNetworkEvent = SystemClock.elapsedRealtime();
        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                long now = SystemClock.elapsedRealtime();
                if (now - lastNetworkEvent < NETWORK_QUIET_MS) return;
                lastNetworkEvent = now;
                engine.handle(TriggerEvent.of(TriggerType.NETWORK_CONNECTED));
            }

            @Override
            public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                // Android calls this often; only a change between Wi-Fi and mobile data is worth a line.
                final String kind = HomeWifi.kind(capabilities);
                handler.post(() -> {
                    if (kind.equals(internetKind)) return;
                    internetKind = kind;
                    log.log("Internet is now over " + kind);
                });
            }
        };
        try {
            getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(networkCallback);
        } catch (RuntimeException e) {
            log.log("Network trigger unavailable: " + e.getMessage());
            networkCallback = null;
        }
    }

    /** Wakes at the start of each minute so "at a time of day" rules fire on time. */
    private void scheduleTick() {
        long delay = 60000L - (System.currentTimeMillis() % 60000L) + 500L;
        handler.postDelayed(tick, delay);
    }
}
