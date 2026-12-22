package app.carrules;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/**
 * A check that Android itself runs about every 15 minutes, also after a restart: if the service should be
 * running and is not, start it again. This backs up the boot receiver, which some head units skip.
 */
public class KeepAliveJob extends JobService {
    private static final int JOB_ID = 1;
    private static final long PERIOD_MS = 15L * 60L * 1000L;

    /** Sets up or removes the periodic check to match the settings. */
    static void schedule(Context context) {
        try {
            JobScheduler jobs = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (jobs == null) return;
            if (!AutomationService.wanted(context)) {
                jobs.cancel(JOB_ID);
                return;
            }
            // Scheduling again would restart the 15 minutes, so leave an existing one alone.
            for (JobInfo job : jobs.getAllPendingJobs()) {
                if (job.getId() == JOB_ID) return;
            }
            jobs.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(context, KeepAliveJob.class))
                    .setPeriodic(PERIOD_MS)
                    .setPersisted(true)
                    // Always true in a car; some Android versions refuse a job with no condition at all.
                    .setRequiresBatteryNotLow(true)
                    .build());
        } catch (RuntimeException e) {
            AppGraph.log(context).log("Could not set up the restart check: " + e.getMessage());
        }
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        AutomationService.ensureRunning(this, false);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
