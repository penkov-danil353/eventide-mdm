package ru.eventide;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

import ru.eventide.commands.DeviceController;
import ru.eventide.sync.PollingService;
import ru.eventide.sync.PollingWorker;
import ru.eventide.utils.AppLogger;
import ru.eventide.utils.SharedPrefsManager;

public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {

            String savedConfigStr = SharedPrefsManager.getCurrentPolicy(context);
            AppLogger.e(context, TAG, savedConfigStr);
            AppLogger.i(context, TAG, "start sync (PeriodicWork)");
            PeriodicWorkRequest syncRequest = new PeriodicWorkRequest.Builder(
                    PollingWorker.class,
                    15, TimeUnit.MINUTES
            ).build();
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    "mdm_sync_work",
                    ExistingPeriodicWorkPolicy.KEEP,
                    syncRequest
            );

            AppLogger.i(context, TAG, "start sync (Service)");
            Intent serviceIntent = new Intent(context, PollingService.class);
            context.startForegroundService(serviceIntent);

            String kioskPackage = SharedPrefsManager.getKioskPackage(context);
            if (kioskPackage != null) {
                try {
                    DeviceController deviceController = new DeviceController(context);
                    deviceController.enableKioskMode(kioskPackage);
                    AppLogger.i(context, TAG, "kiosk mode restored for the package " + kioskPackage);
                } catch (Exception e) {
                    AppLogger.e(context, TAG, "kiosk mode restore error: ", e);
                }
            }

        }
    }
}
