package fix.backup;

import android.app.job.*;
import android.content.*;

/** Copias automaticas diarias: local (sem rede) e Google Drive (com rede). */
public class BackupJobService extends JobService {
    public static final int JOB_DRIVE = 73010, JOB_LOCAL = 73011;
    static final long DAY = 24L * 60 * 60 * 1000;

    /** Copia automatica no Google Drive. */
    public static void schedule(Context c, boolean on) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        if (!on) { js.cancel(JOB_DRIVE); return; }
        boolean wifi = BackupCore.prefs(c).getBoolean("wifi_only", true);
        js.schedule(new JobInfo.Builder(JOB_DRIVE, new ComponentName(c, BackupJobService.class))
                .setPeriodic(DAY)
                .setRequiredNetworkType(wifi ? JobInfo.NETWORK_TYPE_UNMETERED : JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(true).setPersisted(true).build());
    }

    /** Copia automatica local. */
    public static void scheduleLocal(Context c, boolean on) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        if (!on) { js.cancel(JOB_LOCAL); return; }
        js.schedule(new JobInfo.Builder(JOB_LOCAL, new ComponentName(c, BackupJobService.class))
                .setPeriodic(DAY).setRequiresBatteryNotLow(true).setPersisted(true).build());
    }

    @Override public boolean onStartJob(final JobParameters params) {
        final int id = params.getJobId();
        new Thread(() -> {
            SharedPreferences sp = BackupCore.prefs(this);
            try {
                if (id == JOB_LOCAL) LocalBackup.backup(this, null);
                else if (DriveSync.account(this) != null) DriveSync.backup(this, null, null);
                sp.edit().remove(id == JOB_LOCAL ? "local_error" : "drive_error").apply();
            } catch (Throwable t) {
                sp.edit().putString(id == JOB_LOCAL ? "local_error" : "drive_error",
                        "Falha na cópia automática em " + BackupCore.now() + ": " + t.getMessage()).apply();
            }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
