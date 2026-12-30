package app.marycielo.rapanui;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Actualiza en segundo plano, solo con conexión. */
public class Refresco extends JobService {
  static void pedir(Context c) {
    JobInfo.Builder b = new JobInfo.Builder(1, new ComponentName(c, Refresco.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
    if (android.os.Build.VERSION.SDK_INT >= 31) b.setExpedited(true); else b.setOverrideDeadline(1000);
    JobScheduler s = c.getSystemService(JobScheduler.class);
    if (s.schedule(b.build()) != JobScheduler.RESULT_SUCCESS)
      s.schedule(new JobInfo.Builder(1, new ComponentName(c, Refresco.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
  }
  @Override public boolean onStartJob(JobParameters p) {
    new Thread(() -> { Datos.actualizar(this); Aviso.revisar(this); Version.buscar(this, false); Widget.pintar(this, false); jobFinished(p, false); }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return true; }
}
