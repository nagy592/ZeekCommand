package app.carrules;

import android.content.Context;
import app.carrules.core.RuleEngine;
import java.io.File;

/** Builds the shared pieces once so the service and the editor use the same log and scheduler. */
final class AppGraph {
    private static AndroidScheduler scheduler;
    private static FileEventLog log;

    private AppGraph() {}

    static synchronized AndroidScheduler scheduler() {
        if (scheduler == null) scheduler = new AndroidScheduler();
        return scheduler;
    }

    static synchronized FileEventLog log(Context context) {
        if (log == null) {
            File file = new File(context.getApplicationContext().getFilesDir(), "events.log");
            log = new FileEventLog(file);
        }
        return log;
    }

    static RuleEngine engine(Context context) {
        Context app = context.getApplicationContext();
        final RuleStore store = new RuleStore(app);
        return new RuleEngine(
                () -> store.load(),
                new AndroidActionRunner(app),
                new VehicleSignals(app),
                log(app),
                new WallClock(),
                scheduler());
    }
}
