package app.carrules;

import app.carrules.core.Ports;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Runs delayed actions on one background thread so network calls never block the UI. */
final class AndroidScheduler implements Ports.Scheduler {
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "car-rules-actions");
        t.setDaemon(true);
        return t;
    });

    @Override
    public void schedule(long delayMillis, Runnable task) {
        executor.schedule(task, Math.max(0L, delayMillis), TimeUnit.MILLISECONDS);
    }
}
