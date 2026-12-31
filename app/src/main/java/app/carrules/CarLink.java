package app.carrules;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import app.carrules.core.ChargeTracker;
import app.carrules.core.DriveMemory;
import app.carrules.core.DriveMode;
import app.carrules.core.DoorTracker;
import app.carrules.core.DriveSetting;
import app.carrules.core.Speed;
import app.carrules.core.Sunshade;
import app.carrules.core.Temperature;
import app.carrules.core.TriggerType;
import app.carrules.core.GearState;
import app.carrules.core.ModeTracker;
import app.carrules.core.PassengerClimate;
import app.carrules.core.ProfileTracker;
import app.carrules.core.Profiles;
import app.carrules.core.SeatTracker;
import app.carrules.core.Seats;
import app.carrules.core.ChargeUnlock;
import app.carrules.core.Tailgate;
import app.carrules.core.TriggerEvent;
import app.carrules.core.WindowTracker;
import app.carrules.core.Windows;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * The live connection to the car (ECARX AdaptAPI, through reflection). It reads the gear and the drive
 * mode a little more than once a second on its own thread.
 *
 * It can change the drive mode and the comfort settings listed in {@link PassengerClimate}, which like
 * the car's own controls work in any gear, and the tailgate height, in P only.
 */
final class CarLink {
    interface Listener {
        /** Called on the main thread when the gear or drive mode reading changes. */
        void carChanged();
    }

    interface Report {
        void line(String text);
    }

    static final String CAR_CLASS = "com.ecarx.xui.adaptapi.car.Car";
    static final int FUNCTION_DRIVE_MODE = 0x22010100;

    private static final int SENSOR_GEAR = 0x00200200;
    private static final int SENSOR_PASSENGER_SEAT = 0x00203400;
    private static final long POLL_MS = 700L;
    /** A gear reading older than this no longer counts. */
    private static final long STALE_MS = 4000L;
    private static final long RECONNECT_MS = 10000L;
    private static final int NONE = Integer.MIN_VALUE;
    /** The car's "whole car" zone, 0x80000000. */
    private static final int ZONE_ALL = 0x80000000;
    /** How long a command waits for the car to be ready, for example just after the head unit started. */
    private static final long READY_WAIT_MS = 25000L;

    private static CarLink instance;

    static synchronized CarLink get(Context context) {
        if (instance == null) instance = new CarLink(context.getApplicationContext());
        return instance;
    }

    private final Context context;
    private final boolean present;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new CopyOnWriteArrayList<Listener>();
    private final ScheduledExecutorService worker;

    private volatile int gear = NONE;
    private volatile long gearAt;
    private volatile int driveMode = NONE;
    private volatile Boolean passenger;
    /** The three rear seats, left, middle, right: 0 unknown, 1 empty, 2 occupied, two bits each. */
    private volatile int rearState;
    private int announcedRear;
    private volatile int plug = NONE;
    private volatile int camping = NONE;
    private volatile int pet = NONE;
    private volatile int chargeUnlock = NONE;
    /** The driver profile and sub profile once steady (see ProfileTracker); NONE while switching or unknown. */
    private volatile int steadyProfile = NONE;
    private volatile int steadySub = NONE;

    // Touched only by the worker thread.
    private Object sensorPart;
    private Method sensorRead;
    private Object functionPart;
    private Method functionRead;
    private Method functionZonedRead;
    private Object profileMgr;
    private final ProfileTracker profiles = new ProfileTracker();
    private boolean doorsChanged;
    private int failures;
    private long nextConnect;
    private GearState announcedGear = GearState.UNKNOWN;
    private int announcedMode = NONE;
    private Boolean announcedPassenger;
    private int announcedPlug = NONE;
    private int announcedCamping = NONE;
    private int announcedPet = NONE;
    private final DriveMemory driveMemory = new DriveMemory();
    private final SeatTracker passengerSeat = new SeatTracker();
    private final SeatTracker[] rearSeats = {SeatTracker.rear(), SeatTracker.rear(), SeatTracker.rear()};
    private static final String[] REAR_NAMES = {Seats.REAR_LEFT, Seats.REAR_MIDDLE, Seats.REAR_RIGHT};
    private final DoorTracker doors = new DoorTracker();
    private final WindowTracker windows = new WindowTracker();
    private final Sunshade.Tracker sunshade = new Sunshade.Tracker();
    /** Last temperatures handed to the rules, and when they were last read. */
    private volatile Boolean sentry;
    private Float lastCabin;
    private Float lastOutside;
    private long nextTemperature;
    /** Last speed read (km/h), when, and the last speed handed to the rules. */
    private volatile Float lastSpeed;
    private volatile long lastSpeedAt;
    private Float lastSpeedSent;
    private long nextSpeed;
    private final ArrayDeque<TriggerEvent> doorEvents = new ArrayDeque<TriggerEvent>();

    private CarLink(Context context) {
        this.context = context;
        this.present = Refl.cls(CAR_CLASS) != null;
        if (!present) {
            worker = null;
            return;
        }
        worker = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "car-link");
                t.setDaemon(true);
                return t;
            }
        });
        worker.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                try {
                    poll();
                } catch (Throwable ignored) {
                    // One bad read must not stop the polling.
                }
            }
        }, 0, POLL_MS, TimeUnit.MILLISECONDS);
    }

    /** True if this device has the car maker's interface at all. */
    boolean present() {
        return present;
    }

    GearState gearState() {
        if (!present) return GearState.NO_CAR;
        int value = gear;
        if (value == NONE || SystemClock.elapsedRealtime() - gearAt > STALE_MS) return GearState.UNKNOWN;
        return GearState.fromSensor(value);
    }

    /** Whether someone is in the front passenger seat, or null if the car has not said. */
    Boolean passengerSeated() {
        return passenger;
    }

    /** Whether someone sits in the given seat (see Seats), or null if the car has not said. */
    Boolean seatOccupied(String seat) {
        String name = Seats.normalise(seat);
        if (Seats.FRONT.equals(name)) return passenger;
        for (int i = 0; i < REAR_NAMES.length; i++) {
            if (REAR_NAMES[i].equals(name)) {
                int value = (rearState >> (2 * i)) & 3;
                return value == 0 ? null : Boolean.valueOf(value == 2);
            }
        }
        return null;
    }

    /** The driver profile number (1 to 5) once steady, or null while switching or unknown. */
    Integer driverProfile() {
        int value = steadyProfile;
        return value == NONE ? null : Integer.valueOf(value);
    }

    /** The sub profile number (1 to 3) once steady, or null while switching or unknown. */
    Integer subProfile() {
        int value = steadySub;
        return value == NONE ? null : Integer.valueOf(value);
    }

    /** The charge plug state number, or null if the car has not reported one. */
    Integer plugState() {
        int value = plug;
        return value == NONE ? null : Integer.valueOf(value);
    }

    /** Doors and central lock: the state the rules ask about. */
    /** True if "auto-unlock charging port when charging ends" is on, false off, null if the car gives no clear answer. */
    Boolean chargeAutoUnlock() {
        int value = chargeUnlock;
        return value == NONE ? null : ChargeUnlock.isOn(Integer.valueOf(value));
    }

    DoorTracker doors() {
        return doors;
    }

    /** True if sentry mode is on, false off, null if not known. */
    Boolean sentryOn() {
        return sentry;
    }

    /** True if the sunshade is open, false closed, null if not known. */
    Boolean sunshadeOpen() {
        return sunshade.isOpen();
    }

    /** The windows: the state the rules ask about. */
    WindowTracker windows() {
        return windows;
    }

    /** The door, lock and window events since the last call, oldest first. */
    List<TriggerEvent> takeDoorEvents() {
        synchronized (doorEvents) {
            List<TriggerEvent> out = new ArrayList<TriggerEvent>(doorEvents);
            doorEvents.clear();
            return out;
        }
    }

    /** The camping mode signal, or null if the car has not reported one. */
    Integer campingState() {
        int value = camping;
        return value == NONE ? null : Integer.valueOf(value);
    }

    /** The pet mode signal, or null if the car has not reported one. */
    Integer petState() {
        int value = pet;
        return value == NONE ? null : Integer.valueOf(value);
    }

    /** Writes a changed cabin mode signal to the log, so it can be checked against the car's screen. */
    private int watched(String what, int before, Integer now) {
        int value = now == null ? NONE : now;
        if (before != NONE && value != NONE && value != before) {
            AppGraph.log(context).log(what + " signal: " + before + " to " + value);
        }
        return value;
    }

    private static final String MEMORY_PREFS = "zeekcontrol_car";
    private static final String KEY_LAST_MODE = "last_drive_mode";

    /** The mode in use when the car was last parked, or null if none has been seen yet. */
    DriveMode lastDriveMode() {
        return DriveMode.fromLabel(
                context.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_MODE, ""));
    }

    private void remember(DriveMode mode) {
        if (mode == null) return;
        if (mode != lastDriveMode()) AppGraph.log(context).log("Drive mode remembered: " + mode.label);
        context.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_LAST_MODE, mode.label).apply();
    }

    /** The drive mode number, or null if the car has not reported one. */
    Integer driveMode() {
        int value = driveMode;
        return value == NONE ? null : Integer.valueOf(value);
    }

    static String driveModeName(Integer code) {
        if (code == null) return "unknown";
        DriveMode mode = DriveMode.fromCode(code);
        return mode == null ? Refl.hex(code) : mode.label;
    }

    void addListener(Listener listener) {
        listeners.add(listener);
    }

    void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    // ----- reading -----

    private void poll() {
        if (sensorRead == null && SystemClock.elapsedRealtime() >= nextConnect) connect();
        if (sensorRead != null) {
            try {
                Object value = Refl.callEx(sensorPart, sensorRead, Integer.valueOf(SENSOR_GEAR));
                if (value instanceof Number) {
                    gear = ((Number) value).intValue();
                    gearAt = SystemClock.elapsedRealtime();
                    failures = 0;
                } else {
                    failures++;
                }
            } catch (Exception e) {
                failures++;
            }
            if (failures >= 5) {
                // The car may have been asleep; start over with a fresh connection.
                sensorRead = null;
                functionRead = null;
                functionZonedRead = null;
                profileMgr = null;
                profiles.reset();
                failures = 0;
            }
        }
        Integer mode = readFunction(FUNCTION_DRIVE_MODE);
        driveMode = mode == null ? NONE : mode;
        remember(driveMemory.update(gearState(), mode));
        Integer state = readFunction(ChargeTracker.FUNCTION_PLUG_STATE);
        plug = state == null ? NONE : state;
        camping = watched("Camping mode", camping, readFunction(ModeTracker.FUNCTION_CAMPING));
        pet = watched("Pet mode", pet, readFunction(ModeTracker.FUNCTION_PET));
        sentry = DriveSetting.onOff(readFunction(DriveSetting.SENTRY_STATUS));
        Integer unlock = readFunction(ChargeUnlock.FUNCTION);
        chargeUnlock = unlock == null ? NONE : unlock;
        long tick = SystemClock.elapsedRealtime();
        passenger = passengerSeat.update(readSensor(SENSOR_PASSENGER_SEAT), tick);
        int rear = 0;
        for (int i = 0; i < rearSeats.length; i++) {
            Boolean in = rearSeats[i].update(readZoned(Seats.FUNCTION_ROW_ODS, Seats.zone(REAR_NAMES[i])), tick);
            if (in != null) rear |= (in ? 2 : 1) << (2 * i);
        }
        rearState = rear;
        readDoors();
        readProfile();
        readTemperatures();
        readSpeed();
        announce();
    }

    /** Reads the driver profile; changes that have lasted a moment go to the same queue as the door events. */
    private void readProfile() {
        Integer id = profileMgr == null ? null : profileNumber("getCurrentId");
        Integer pref = profileMgr == null ? null : profileNumber("getCurrentPreference");
        List<TriggerEvent> events = profiles.update(id, pref, SystemClock.elapsedRealtime());
        Integer steady = profiles.profile();
        Integer steadySubNumber = profiles.sub();
        steadyProfile = steady == null ? NONE : steady;
        steadySub = steadySubNumber == null ? NONE : steadySubNumber;
        if (events.isEmpty()) return;
        for (TriggerEvent event : events) {
            AppGraph.log(context).log("Driver profile: " + event.type.label + " " + event.value);
        }
        synchronized (doorEvents) {
            doorEvents.addAll(events);
            while (doorEvents.size() > 40) doorEvents.removeFirst();
        }
        doorsChanged = true;
    }

    /**
     * Every few seconds reads the cabin and outside temperature; a change of a tenth of a degree or more goes to
     * the rules as a "rises above" and a "falls below" event (each rule checks its own number).
     */
    private void readTemperatures() {
        long now = SystemClock.elapsedRealtime();
        if (now < nextTemperature) return;
        nextTemperature = now + 5000L;
        List<TriggerEvent> events = new ArrayList<TriggerEvent>();
        Float cabin = readSensorDecimal(Temperature.SENSOR_CABIN);
        if (Temperature.valid(cabin) && (lastCabin == null || Math.abs(cabin - lastCabin) >= 0.1f)) {
            lastCabin = cabin;
            events.add(TriggerEvent.temperature(TriggerType.TEMP_ABOVE, Temperature.CABIN, cabin));
            events.add(TriggerEvent.temperature(TriggerType.TEMP_BELOW, Temperature.CABIN, cabin));
        }
        Float outside = readSensorDecimal(Temperature.SENSOR_OUTSIDE);
        if (Temperature.valid(outside) && (lastOutside == null || Math.abs(outside - lastOutside) >= 0.1f)) {
            lastOutside = outside;
            events.add(TriggerEvent.temperature(TriggerType.TEMP_ABOVE, Temperature.OUTSIDE, outside));
            events.add(TriggerEvent.temperature(TriggerType.TEMP_BELOW, Temperature.OUTSIDE, outside));
        }
        if (events.isEmpty()) return;
        synchronized (doorEvents) {
            doorEvents.addAll(events);
            while (doorEvents.size() > 40) doorEvents.removeFirst();
        }
        doorsChanged = true;
    }

    /**
     * Once a second reads the road speed; a change of half a km/h or more goes to the rules as a "rises above"
     * and a "falls below" event (each rule checks its own number).
     */
    private void readSpeed() {
        long now = SystemClock.elapsedRealtime();
        if (now < nextSpeed) return;
        nextSpeed = now + 1000L;
        Float kmh = Speed.kmh(readSensorDecimal(Speed.SENSOR));
        if (kmh == null) return;
        lastSpeed = kmh;
        lastSpeedAt = now;
        if (lastSpeedSent != null && Math.abs(kmh - lastSpeedSent) < 0.5f) return;
        lastSpeedSent = kmh;
        synchronized (doorEvents) {
            doorEvents.add(TriggerEvent.speed(TriggerType.SPEED_ABOVE, kmh));
            doorEvents.add(TriggerEvent.speed(TriggerType.SPEED_BELOW, kmh));
            while (doorEvents.size() > 40) doorEvents.removeFirst();
        }
        doorsChanged = true;
    }

    /** The road speed in km/h if it was read in the last 5 s, otherwise null. */
    Float speed() {
        Float kmh = lastSpeed;
        return kmh != null && SystemClock.elapsedRealtime() - lastSpeedAt <= 5000L ? kmh : null;
    }

    /** The latest cabin or outside temperature in degrees, or null if the car does not say. */
    Float temperature(String where) {
        if (Temperature.OUTSIDE.equalsIgnoreCase(where)) return lastOutside;
        return lastCabin;
    }

    /** A decimal reading from the car's sensor part (getSensorLatestValue), or null. */
    private Float readSensorDecimal(int id) {
        if (sensorPart == null) return null;
        try {
            Method method = Refl.find(sensorPart.getClass(), "getSensorLatestValue", int.class);
            if (method == null) return null;
            Object value = Refl.callEx(sensorPart, method, Integer.valueOf(id));
            return value instanceof Number ? Float.valueOf(((Number) value).floatValue()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** A whole number from the car's profile manager, or null. */
    private Integer profileNumber(String name) {
        try {
            Method method = Refl.find(profileMgr.getClass(), name);
            if (method == null) return null;
            Object value = Refl.callEx(profileMgr, method);
            return value instanceof Number ? Integer.valueOf(((Number) value).intValue()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Reads the four doors and the central lock; what changed waits in the queue for the service. */
    private void readDoors() {
        if (functionRead == null) {
            // Without a connection nothing is known, so conditions must not pass on old readings.
            doors.reset();
            windows.reset();
            sunshade.reset();
            return;
        }
        List<TriggerEvent> windowEvents = windows.update(
                readWindow(Windows.Window.DRIVER.zone), readWindow(Windows.Window.PASSENGER.zone),
                readWindow(Windows.Window.REAR_LEFT.zone), readWindow(Windows.Window.REAR_RIGHT.zone));
        Integer lock = readFunction(DoorTracker.FUNCTION_LOCK);
        if (lock == null) lock = readZoned(DoorTracker.FUNCTION_LOCK, ZONE_ALL);
        List<TriggerEvent> events = doors.update(
                readZoned(DoorTracker.FUNCTION_DOOR, DoorTracker.Door.DRIVER.zone),
                readZoned(DoorTracker.FUNCTION_DOOR, DoorTracker.Door.PASSENGER.zone),
                readZoned(DoorTracker.FUNCTION_DOOR, DoorTracker.Door.REAR_RIGHT.zone),
                readZoned(DoorTracker.FUNCTION_DOOR, DoorTracker.Door.REAR_LEFT.zone),
                lock);
        events = new ArrayList<TriggerEvent>(events);
        events.addAll(windowEvents);
        events.addAll(sunshade.update(readZoned(Sunshade.FUNCTION, Sunshade.ZONE)));
        if (events.isEmpty()) return;
        synchronized (doorEvents) {
            doorEvents.addAll(events);
            while (doorEvents.size() > 40) doorEvents.removeFirst();
        }
        doorsChanged = true;
    }

    /** A window's position in percent open, or null. 1016 is the car's answer for a window that does not exist. */
    private Integer readWindow(int zone) {
        if (functionPart == null) return null;
        try {
            Method method = Refl.find(functionPart.getClass(), "getCustomizeFunctionValue", int.class, int.class);
            if (method == null) return null;
            Object value = Refl.callEx(functionPart, method, Integer.valueOf(Windows.FUNCTION_POSITION),
                    Integer.valueOf(zone));
            if (!(value instanceof Number)) return null;
            float f = ((Number) value).floatValue();
            return f >= 0f && f <= 100f ? Integer.valueOf(Math.round(f)) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Integer readZoned(int id, int zone) {
        if (functionZonedRead == null) return null;
        try {
            Object value = Refl.callEx(functionPart, functionZonedRead, Integer.valueOf(id), Integer.valueOf(zone));
            return value instanceof Number ? Integer.valueOf(((Number) value).intValue()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void connect() {
        nextConnect = SystemClock.elapsedRealtime() + RECONNECT_MS;
        CarConnector engine = new CarConnector(context);
        Object car = engine.openCar();
        if (car == null) return;
        sensorPart = null;
        sensorRead = null;
        profileMgr = null;
        try {
            Method getter = Refl.find(car.getClass(), "getUserProfileManager");
            if (getter != null) profileMgr = Refl.callEx(car, getter);
        } catch (Exception ignored) {
            // No driver profiles on this car; those rules then stay blocked.
        }
        for (Map.Entry<String, Object> entry : engine.partsOf(car).entrySet()) {
            Object part = entry.getValue();
            // The sensor manager is where the gear was read from in the car; prefer it over any other part.
            boolean sensorManager = entry.getKey().equals("getSensorManager");
            for (Method m : Refl.methods(part.getClass())) {
                Class<?>[] types = m.getParameterTypes();
                if (types.length != 1 || types[0] != int.class || m.getReturnType() == void.class) continue;
                if (m.getName().equals("getSensorEvent") && (sensorManager || sensorRead == null)) {
                    sensorPart = part;
                    sensorRead = m;
                } else if (m.getName().equals("getFunctionValue")) {
                    functionPart = part;
                    functionRead = m;
                }
            }
        }
        functionZonedRead = functionPart == null ? null
                : Refl.find(functionPart.getClass(), "getFunctionValue", int.class, int.class);
    }

    private Integer readSensor(int id) {
        if (sensorRead == null) return null;
        try {
            Object value = Refl.callEx(sensorPart, sensorRead, Integer.valueOf(id));
            return value instanceof Number ? Integer.valueOf(((Number) value).intValue()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Integer readFunction(int id) {
        if (functionRead == null) return null;
        try {
            Object value = Refl.callEx(functionPart, functionRead, Integer.valueOf(id));
            return value instanceof Number ? Integer.valueOf(((Number) value).intValue()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void announce() {
        GearState now = gearState();
        int mode = driveMode;
        Boolean seat = passenger;
        int charge = plug;
        boolean doorNews = doorsChanged;
        doorsChanged = false;
        int rear = rearState;
        if (!doorNews && rear == announcedRear && now == announcedGear && mode == announcedMode
                && seat == announcedPassenger && charge == announcedPlug && camping == announcedCamping && pet == announcedPet) return;
        announcedCamping = camping;
        announcedPet = pet;
        announcedPlug = charge;
        announcedPassenger = seat;
        announcedRear = rear;
        announcedGear = now;
        announcedMode = mode;
        main.post(new Runnable() {
            @Override
            public void run() {
                for (Listener listener : listeners) listener.carChanged();
            }
        });
    }

    // ----- commands -----

    /**
     * Changes the drive mode for a rule and returns what happened. Throws if the car did not change.
     * Blocks while it waits, so it must not be called on the main thread.
     */
    String setDriveMode(final DriveMode mode) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        Future<String> task = worker.submit(new Callable<String>() {
            @Override
            public String call() throws Exception {
                final String[] last = {""};
                boolean done = send(mode, new Report() {
                    @Override
                    public void line(String text) {
                        last[0] = text;
                    }
                });
                if (!done) throw new IllegalStateException(last[0]);
                return last[0];
            }
        });
        try {
            return task.get(READY_WAIT_MS + 20000L, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
    }

    /** The test button: the same command, reporting each step on the main thread. */
    void testDriveMode(final DriveMode mode, final Report report) {
        if (!present) {
            report.line("This device has no car interface.");
            return;
        }
        worker.execute(new Runnable() {
            @Override
            public void run() {
                Report steps = new Report() {
                    @Override
                    public void line(final String text) {
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                report.line(text);
                            }
                        });
                    }
                };
                try {
                    send(mode, steps);
                } catch (Throwable t) {
                    steps.line("Stopped: " + Refl.brief(t));
                }
            }
        });
    }

    /** Worker thread only. True if the car is in the wanted mode afterwards; the last line says why not. */
    private boolean send(DriveMode mode, Report report) throws Exception {
        report.line("Asking for " + mode.label + " (" + Refl.hex(mode.code) + ")");
        long end = SystemClock.elapsedRealtime() + READY_WAIT_MS;
        Integer before;
        while (true) {
            poll();
            before = readFunction(FUNCTION_DRIVE_MODE);
            if (before != null || SystemClock.elapsedRealtime() > end) break;
            Thread.sleep(1000);
        }
        if (before == null) {
            report.line("Not sent: the car is not answering about its drive mode.");
            return false;
        }
        report.line("Before: " + driveModeName(before));
        if (before == mode.code) {
            report.line("Already in " + mode.label + ", nothing sent.");
            return true;
        }
        Method write = Refl.find(functionPart.getClass(), "setFunctionValue", int.class, int.class);
        if (write == null) {
            report.line("Not sent: the car has no way to set this.");
            return false;
        }
        Object answer;
        try {
            answer = Refl.callEx(functionPart, write,
                    Integer.valueOf(FUNCTION_DRIVE_MODE), Integer.valueOf(mode.code));
        } catch (Exception e) {
            report.line("The car refused: " + Refl.brief(e));
            return false;
        }
        report.line("The car answered: " + Refl.show(answer));
        Thread.sleep(2000);
        poll();
        Integer after = readFunction(FUNCTION_DRIVE_MODE);
        if (after != null && after == mode.code) {
            report.line("Drive mode is now " + mode.label + ".");
            return true;
        }
        report.line("No change: the car still says " + driveModeName(after) + ".");
        return false;
    }

    // ----- the tailgate -----

    /** For a rule. Blocks, and throws if the height did not change. */
    String setTailgate(final int percent) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        Future<String> task = worker.submit(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return Tailgate.set(new Tailgate.Car() {
                    @Override
                    public Integer read() {
                        return readFunction(Tailgate.FUNCTION_PERCENT);
                    }

                    @Override
                    public void write(int value) throws Exception {
                        Method method = functionPart == null ? null
                                : Refl.find(functionPart.getClass(), "setFunctionValue", int.class, int.class);
                        if (method == null) throw new IllegalStateException("the car has no way to set this");
                        Refl.callEx(functionPart, method, Integer.valueOf(Tailgate.FUNCTION_PERCENT),
                                Integer.valueOf(value));
                    }
                }, percent, gearState(), new PassengerClimate.Pause() {
                    @Override
                    public void forTheCarToAct() throws InterruptedException {
                        Thread.sleep(2000);
                    }
                });
            }
        });
        try {
            return task.get(READY_WAIT_MS + 20000L, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
    }

    // ----- the charge port setting -----

    /** For a rule: "On" or "Off". Blocks, and throws if the setting did not change. */
    String setChargeUnlock(String state) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        final Boolean on = ChargeUnlock.wanted(state);
        if (on == null) throw new IllegalStateException("The charge-port setting is not set up correctly.");
        Future<String> task = worker.submit(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return ChargeUnlock.set(new ChargeUnlock.Car() {
                    @Override
                    public Integer read() {
                        return readFunction(ChargeUnlock.FUNCTION);
                    }

                    @Override
                    public void write(int value) throws Exception {
                        Method method = functionPart == null ? null
                                : Refl.find(functionPart.getClass(), "setFunctionValue", int.class, int.class);
                        if (method == null) throw new IllegalStateException("the car has no way to set this");
                        Refl.callEx(functionPart, method, Integer.valueOf(ChargeUnlock.FUNCTION),
                                Integer.valueOf(value));
                    }
                }, on, gearState(), new PassengerClimate.Pause() {
                    @Override
                    public void forTheCarToAct() throws InterruptedException {
                        Thread.sleep(1500);
                    }
                });
            }
        });
        try {
            return task.get(READY_WAIT_MS + 15000L, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
    }

    // ----- the driver profile -----

    /**
     * For a rule: the profile and sub profile as the rule's text gives them ("Keep" or a number). Blocks while
     * the car loads the profile (about three seconds), and throws if the car did not end up as asked.
     */
    String setProfile(String profileText, String subText) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        final Integer profile = Profiles.number(profileText);
        final Integer sub = Profiles.number(subText);
        Future<String> task = worker.submit(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                if (profileMgr == null) throw new IllegalStateException("The car gives no driver profile access.");
                return Profiles.set(new Profiles.Car() {
                    @Override
                    public Integer currentProfile() {
                        return profileNumber("getCurrentId");
                    }

                    @Override
                    public Integer currentSub() {
                        return profileNumber("getCurrentPreference");
                    }

                    @Override
                    public void login(int number) throws Exception {
                        callProfile("loginUserProfile", number);
                    }

                    @Override
                    public void selectSub(int number) throws Exception {
                        callProfile("switchPreference", number);
                    }
                }, profile, sub, gearState(), new Profiles.Wait() {
                    @Override
                    public void pause() throws InterruptedException {
                        Thread.sleep(1000);
                    }
                });
            }
        });
        try {
            return task.get(READY_WAIT_MS + 30000L, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
    }

    private void callProfile(String name, int number) throws Exception {
        Method method = Refl.find(profileMgr.getClass(), name, int.class);
        if (method == null) throw new IllegalStateException("the car has no way to do this (" + name + ")");
        Refl.callEx(profileMgr, method, Integer.valueOf(number));
    }

    // ----- the sunshade -----

    /** For a rule: how far open, in percent (0 closes). Blocks while it moves, and throws if it does not get there. */
    String setSunshade(final int percent) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return Sunshade.set(new Sunshade.Car() {
                    @Override
                    public Integer read() {
                        return readZoned(Sunshade.FUNCTION, Sunshade.ZONE);
                    }

                    @Override
                    public void write(int position) throws Exception {
                        writeFunction(Sunshade.FUNCTION, Sunshade.ZONE, position);
                    }
                }, percent, gearState(), new PassengerClimate.Pause() {
                    @Override
                    public void forTheCarToAct() throws InterruptedException {
                        Thread.sleep(1500);
                    }
                });
            }
        }, 40000L);
    }

    // ----- Drive setup: energy regeneration and one-pedal driving -----

    /** For a rule: "Standard" or "Strong". Blocks, and throws if the setting did not change. */
    String setRegen(final String level) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return DriveSetting.setRegen(driveSettingCar(), level, gearState(), shortPause());
            }
        }, 15000L);
    }

    /** For a rule: "On" or "Off". Blocks, and throws if the setting did not change. */
    String setOnePedal(final String state) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return DriveSetting.setOnePedal(driveSettingCar(), state, gearState(), shortPause());
            }
        }, 15000L);
    }

    /** For a rule: "On" or "Off". Blocks, and throws if the setting did not change. */
    String setAwayLock(final String state) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return DriveSetting.setAwayLock(driveSettingCar(), state, gearState(), shortPause());
            }
        }, 15000L);
    }

    /** For a rule: "On" or "Off". Blocks, and throws if the setting did not change. */
    String setSentry(final String state) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return DriveSetting.setSentry(driveSettingCar(), state, gearState(), shortPause());
            }
        }, 15000L);
    }

    /** For a rule: "1", "2" or "3". Blocks, and throws if the preset did not take. */
    String setPassengerPreset(final String preset) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return DriveSetting.setPassengerPreset(driveSettingCar(), preset, gearState(), shortPause());
            }
        }, 15000L);
    }

    /** For a rule: "On" or "Off". Blocks, and throws if the setting did not change. */
    String setBlindWithWindows(final String state) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        return onWorker(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return DriveSetting.setBlindWithWindows(driveSettingCar(), state, gearState(), shortPause());
            }
        }, 15000L);
    }

    private DriveSetting.Car driveSettingCar() {
        return new DriveSetting.Car() {
            @Override
            public Integer read(int function) {
                return readFunction(function);
            }

            @Override
            public void write(int function, int value) throws Exception {
                Method method = functionPart == null ? null
                        : Refl.find(functionPart.getClass(), "setFunctionValue", int.class, int.class);
                if (method == null) throw new IllegalStateException("the car has no way to set this");
                Refl.callEx(functionPart, method, Integer.valueOf(function), Integer.valueOf(value));
            }

            @Override
            public void writeZoned(int function, int zone, int value) throws Exception {
                writeFunction(function, zone, value);
            }

            @Override
            public Integer readZoned(int function, int zone) {
                return CarLink.this.readZoned(function, zone);
            }
        };
    }

    private static PassengerClimate.Pause shortPause() {
        return new PassengerClimate.Pause() {
            @Override
            public void forTheCarToAct() throws InterruptedException {
                Thread.sleep(1500);
            }
        };
    }

    private void writeFunction(int function, int zone, int value) throws Exception {
        Method method = functionPart == null ? null
                : Refl.find(functionPart.getClass(), "setFunctionValue", int.class, int.class, int.class);
        if (method == null) throw new IllegalStateException("the car has no way to set this");
        Refl.callEx(functionPart, method, Integer.valueOf(function), Integer.valueOf(zone), Integer.valueOf(value));
    }

    /** Runs a car command on the car's own thread and waits for it, at most the given time after connecting. */
    private String onWorker(Callable<String> job, long millis) throws Exception {
        Future<String> task = worker.submit(job);
        try {
            return task.get(READY_WAIT_MS + millis, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
    }

    // ----- the windows -----

    /** For a rule. Blocks, and throws if a window did not reach the position. */
    String setWindows(final String which, final int percentOpen) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        Future<String> task = worker.submit(new Callable<String>() {
            @Override
            public String call() throws Exception {
                awaitCar();
                return Windows.set(new Windows.Car() {
                    @Override
                    public Integer read(int zone) {
                        return readWindow(zone);
                    }

                    @Override
                    public void write(int zone, int percentOpen) throws Exception {
                        if (functionPart == null) throw new IllegalStateException("the car has no way to set this");
                        // The position is a decimal in the car, so try the decimal setter first.
                        Method decimal = Refl.find(functionPart.getClass(), "setCustomizeFunctionValue",
                                int.class, int.class, float.class);
                        if (decimal != null) {
                            Refl.callEx(functionPart, decimal, Integer.valueOf(Windows.FUNCTION_POSITION),
                                    Integer.valueOf(zone), Float.valueOf(percentOpen));
                            return;
                        }
                        Method whole = Refl.find(functionPart.getClass(), "setFunctionValue",
                                int.class, int.class, int.class);
                        if (whole == null) throw new IllegalStateException("the car has no way to set this");
                        Refl.callEx(functionPart, whole, Integer.valueOf(Windows.FUNCTION_POSITION),
                                Integer.valueOf(zone), Integer.valueOf(percentOpen));
                    }
                }, which, percentOpen, gearState(), new PassengerClimate.Pause() {
                    @Override
                    public void forTheCarToAct() throws InterruptedException {
                        Thread.sleep(1500);
                    }
                });
            }
        });
        try {
            return task.get(READY_WAIT_MS + 30000L, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
    }

    // ----- the comfort settings -----

    interface Climate {
        void done(Map<PassengerClimate.Item, Number> read);
    }

    /** Reads the settings of that part of the cabin; the answer, or null, arrives on the main thread. */
    void readClimate(final PassengerClimate.Part part, final Climate answer) {
        if (!present) {
            answer.done(null);
            return;
        }
        worker.execute(new Runnable() {
            @Override
            public void run() {
                Map<PassengerClimate.Item, Number> values = null;
                try {
                    awaitCar();
                    values = PassengerClimate.readAll(passengerCar(), part);
                } catch (Throwable ignored) {
                    // Reported as no answer.
                }
                final Map<PassengerClimate.Item, Number> read = values;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        answer.done(read);
                    }
                });
            }
        });
    }

    /** For a rule. Blocks, and throws if any setting did not change. */
    String applyPassengerForRule(final Map<PassengerClimate.Item, Number> wanted,
            final PassengerClimate.Part part) throws Exception {
        if (!present) throw new IllegalStateException("This device has no car interface.");
        Future<PassengerClimate.Result> task = worker.submit(new Callable<PassengerClimate.Result>() {
            @Override
            public PassengerClimate.Result call() throws Exception {
                return applyNow(wanted, part);
            }
        });
        PassengerClimate.Result result;
        try {
            result = task.get(READY_WAIT_MS + 20000L, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof Exception ? (Exception) cause : e;
        } catch (TimeoutException e) {
            task.cancel(true);
            throw new IllegalStateException("The car did not answer in time.");
        }
        String text = result.text.replace("\n", "; ");
        if (!result.ok) throw new IllegalStateException(text);
        return text;
    }

    /** Worker thread only. Waits for the car, for example just after the head unit started. */
    private void awaitCar() throws InterruptedException {
        long end = SystemClock.elapsedRealtime() + READY_WAIT_MS;
        while (true) {
            poll();
            if (functionRead != null || SystemClock.elapsedRealtime() > end) return;
            Thread.sleep(1000);
        }
    }

    private PassengerClimate.Result applyNow(Map<PassengerClimate.Item, Number> wanted,
            PassengerClimate.Part part) throws Exception {
        awaitCar();
        return PassengerClimate.apply(passengerCar(), wanted, part, new PassengerClimate.Pause() {
            @Override
            public void forTheCarToAct() throws InterruptedException {
                Thread.sleep(2000);
            }
        });
    }

    private PassengerClimate.Car passengerCar() {
        return new PassengerClimate.Car() {
            @Override
            public Number read(PassengerClimate.Item item) throws Exception {
                if (functionPart == null) return null;
                Method method = item.decimal
                        ? Refl.find(functionPart.getClass(), "getCustomizeFunctionValue", int.class, int.class)
                        : Refl.find(functionPart.getClass(), "getFunctionValue", int.class, int.class);
                if (method == null) return null;
                Object value = Refl.callEx(functionPart, method, item.function, item.zone);
                if (!(value instanceof Number)) return null;
                if (item.decimal) {
                    float f = ((Number) value).floatValue();
                    // Outside this range is the car's way of saying it has nothing.
                    return f >= 10f && f <= 35f ? Float.valueOf(f) : null;
                }
                int v = ((Number) value).intValue();
                return v == 255 || v == -65535 ? null : Integer.valueOf(v);
            }

            @Override
            public void write(PassengerClimate.Item item, Number value) throws Exception {
                Method method = item.decimal
                        ? Refl.find(functionPart.getClass(), "setCustomizeFunctionValue", int.class, int.class,
                                float.class)
                        : Refl.find(functionPart.getClass(), "setFunctionValue", int.class, int.class, int.class);
                if (method == null) throw new IllegalStateException("the car has no way to set this");
                Object second = item.decimal ? (Object) value.floatValue() : (Object) value.intValue();
                Refl.callEx(functionPart, method, item.function, item.zone, second);
            }
        };
    }
}
