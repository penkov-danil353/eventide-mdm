package ru.eventide.sync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import ru.eventide.utils.AppLogger;

public class PollingWorker extends Worker {

    private static final String TAG = "PollingWorker";

    public PollingWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        AppLogger.d(getApplicationContext(), TAG, "background sync via WorkManager");
        SyncEngine engine = new SyncEngine(getApplicationContext());
        boolean success = engine.executeSyncCycle();
        return success ? Result.success() : Result.retry();
    }

}
