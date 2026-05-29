package ru.eventide;

import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE;

import android.Manifest;
import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PersistableBundle;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

import ru.eventide.sync.PollingWorker;
import ru.eventide.utils.AppLogger;
import ru.eventide.utils.SharedPrefsManager;

public class MdmDeviceAdminReceiver extends DeviceAdminReceiver {
    private static final String TAG = "MdmDeviceAdmin";

    @Override
    public void onEnabled(@NonNull Context context, @NonNull Intent intent) {
        super.onEnabled(context, intent);
        schedulePollingWork(context);
        AppLogger.i(context, TAG, "onEnabled");
    }

    @Override
    public void onDisabled(@NonNull Context context, @NonNull Intent intent) {
        super.onDisabled(context, intent);
        AppLogger.i(context, TAG, "onDisabled");
    }

    @Override
    public void onProfileProvisioningComplete(@NonNull Context context, @NonNull Intent intent) {
        super.onProfileProvisioningComplete(context, intent);

        AppLogger.i(context, TAG, "provisioning complete!");
        if (intent.hasExtra(EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE)) {
            PersistableBundle extras = intent.getParcelableExtra(EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE);
            if (extras != null) {
                String enrollmentToken = extras.getString("enrollment_token");
                String serverURL = extras.getString("server_url");
                if (enrollmentToken != null && !enrollmentToken.isEmpty()) {
                    AppLogger.i(context, TAG, "enrollment token found");
                    SharedPrefsManager.saveEnrollmentToken(context, enrollmentToken);
                } else {
                    AppLogger.w(context, TAG, "enrollment token not found");
                }
                if (serverURL != null && !serverURL.isEmpty()) {
                    AppLogger.i(context, TAG, "server URL found: " + serverURL);
                    SharedPrefsManager.saveServerURL(context, serverURL);
                } else {
                    AppLogger.w(context, TAG, "server URL not found");
                }
            }
        } else {
            AppLogger.w(context, TAG, "no admin extras bundle found in intent");
        }

        schedulePollingWork(context);
        grantPermissions(context);
        AppLogger.i(context, TAG, "initialized");
    }

    private void schedulePollingWork(Context context) {
        PeriodicWorkRequest syncRequest = new PeriodicWorkRequest.Builder(
                PollingWorker.class,
                15, TimeUnit.MINUTES
        ).build();

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "mdm_sync_work",
                ExistingPeriodicWorkPolicy.KEEP,
                syncRequest
        );
    }

    private void grantPermissions(Context context) {
        DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName adminComponent = new ComponentName(context, MdmDeviceAdminReceiver.class);

        boolean success = false, success2 = false;
        if (dpm != null && dpm.isDeviceOwnerApp(context.getPackageName())) {
            success = dpm.setPermissionGrantState(
                    adminComponent,
                    context.getPackageName(),
                    Manifest.permission.READ_PHONE_STATE,
                    DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED
            );

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                success2 = dpm.setPermissionGrantState(
                        adminComponent,
                        context.getPackageName(),
                        Manifest.permission.POST_NOTIFICATIONS,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED
                );
            }

            if (success & success2) {
                AppLogger.i(context, TAG, "Permissions were successfully granted");
            } else {
                AppLogger.e(context, TAG, "Permissions granted error");
            }
        }
    }
}
