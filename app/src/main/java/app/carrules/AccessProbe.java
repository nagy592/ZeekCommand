package app.carrules;

import android.graphics.Rect;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Holds what the ACCESS PROBE accessibility service has seen, so the probe screen can show it. This class
 * only stores text; it never taps or changes anything. {@link AccessProbeService} writes into it, and
 * {@link ProbeEngine} reads it back out while the service may or may not be turned on.
 */
final class AccessProbe {
    private static final int MAX_LINES = 400;
    private static final SimpleDateFormat CLOCK = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);

    private static volatile boolean running;
    private static volatile boolean capturing;
    private static volatile String lastWindow = "(none seen yet)";
    private static final List<String> log = new ArrayList<String>();

    private AccessProbe() {}

    static boolean isRunning() {
        return running;
    }

    static boolean isCapturing() {
        return capturing;
    }

    static String lastWindow() {
        return lastWindow;
    }

    static void serviceConnected(boolean connected) {
        running = connected;
        if (!connected) capturing = false;
    }

    static void startCapture() {
        capturing = true;
    }

    static void stopCapture() {
        capturing = false;
    }

    static void clear() {
        synchronized (log) {
            log.clear();
        }
    }

    static int size() {
        synchronized (log) {
            return log.size();
        }
    }

    /** Every captured line from index {@code from} onward (0-based), oldest first. */
    static List<String> newSince(int from) {
        synchronized (log) {
            if (from >= log.size()) return new ArrayList<String>();
            return new ArrayList<String>(log.subList(from, log.size()));
        }
    }

    static void windowChanged(String pkg, CharSequence cls) {
        lastWindow = (pkg == null ? "?" : pkg) + " / " + (cls == null ? "?" : cls);
        if (!capturing) return;
        add(CLOCK.format(new Date()) + "  [screen]  " + lastWindow);
    }

    static void clicked(String pkg, CharSequence cls, String viewId, CharSequence text, CharSequence desc,
            Rect bounds, boolean clickable, Boolean checkable, Boolean checked) {
        if (!capturing) return;
        StringBuilder line = new StringBuilder();
        line.append(CLOCK.format(new Date())).append("  [tap]   ");
        line.append(pkg == null ? "?" : pkg).append(" / ").append(cls == null ? "?" : cls);
        line.append("   id=").append(viewId == null ? "(none)" : viewId);
        line.append("   text=").append(quoted(text));
        line.append("   desc=").append(quoted(desc));
        if (bounds != null) line.append("   bounds=").append(bounds.toShortString());
        line.append("   clickable=").append(clickable);
        if (checkable != null) line.append("   checkable=").append(checkable).append(" checked=").append(checked);
        add(line.toString());
    }

    private static String quoted(CharSequence s) {
        return s == null ? "(none)" : "\"" + s + "\"";
    }

    private static void add(String line) {
        synchronized (log) {
            log.add(line);
            while (log.size() > MAX_LINES) log.remove(0);
        }
    }
}
