package pl.ag.rozliczenia;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
public final class BackupWorker extends Worker {
 public BackupWorker(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
 @NonNull @Override public Result doWork(){try{return NetworkBackup.run(getApplicationContext(),getInputData().getBoolean("force",false))?Result.success():Result.retry();}catch(Exception e){return Result.retry();}}
}
