package ru.eventide.commands;

import android.app.ActivityManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.app.ActivityOptions;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.json.JSONException;
import org.json.JSONObject;

import ru.eventide.MdmDeviceAdminReceiver;
import ru.eventide.utils.AppLogger;
import ru.eventide.utils.MicsUtils;
import ru.eventide.utils.TelemetryManager;
import ru.eventide.utils.SharedPrefsManager;

public class DeviceController {
    private final String TAG = "DeviceController";
    private final Context context;
    private final DevicePolicyManager dpm;
    private final ComponentName adminComponent;

    public DeviceController(Context context) {
        this.context = context.getApplicationContext();
        this.dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        this.adminComponent = new ComponentName(context, MdmDeviceAdminReceiver.class);
    }

    public void lockDevice() throws SecurityException {
        if (dpm != null && dpm.isAdminActive(adminComponent)) {
            dpm.lockNow();
        } else {
            throw new SecurityException("Device owner not active");
        }
    }

    public void rebootDevice(JSONObject payload) throws SecurityException {
        if (dpm != null && dpm.isAdminActive(adminComponent)) {
            int delaySeconds = payload.optInt("delay_seconds", 5);
            final int delayMillis = delaySeconds * 1000;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    AppLogger.d(this.context, TAG, "Executing scheduled device reboot via DPM");
                    dpm.reboot(adminComponent);
                } catch (Exception e) {
                    AppLogger.e(this.context, TAG, "Critical error during reboot execution", e);
                }
            }, delayMillis);

        } else {
            throw new SecurityException("Device owner not active");
        }
    }

    public String getCurrentPolicyHash() {
        String currentPolicyStr = SharedPrefsManager.getCurrentPolicy(context.getApplicationContext());
        String policyHash = "";
        if (currentPolicyStr != null) {
            policyHash = MicsUtils.calculateHash(JsonParser.parseString(currentPolicyStr).getAsJsonObject());
        }
        return policyHash;
    }

    public JSONObject getDeviceStatus(JSONObject payload) throws Exception {
        JSONObject status = new JSONObject();

        status.put("os_version", Build.VERSION.RELEASE);
        status.put("uptime_seconds", SystemClock.elapsedRealtime() / 1000);

        IntentFilter iFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = context.registerReceiver(null, iFilter);
        if (batteryStatus != null) {
            int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int batteryExtraStatus = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean isCharging = (batteryExtraStatus == BatteryManager.BATTERY_STATUS_CHARGING);

            if (level != -1 && scale != -1) {
                float batteryPct = level * 100 / (float) scale;
                status.put("battery_level", batteryPct);
                status.put("is_charging", isCharging);
            } else {
                status.put("battery_level", JSONObject.NULL);
            }
        }

        ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (activityManager != null) {
            ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
            activityManager.getMemoryInfo(memoryInfo);
            status.put("ram_free", memoryInfo.availMem);
            status.put("ram_total", memoryInfo.totalMem);
        } else {
            status.put("ram_free", JSONObject.NULL);
            status.put("ram_total", JSONObject.NULL);
        }

        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        long bytesAvailable = stat.getBlockSizeLong() * stat.getAvailableBlocksLong();
        long bytesTotal = stat.getBlockSizeLong() * stat.getBlockCountLong();
        status.put("storage_free", bytesAvailable);
        status.put("storage_total", bytesTotal);

        String connectionType = TelemetryManager.getNetworkType(context);
        status.put("connection_type", connectionType);

        if (!"NONE".equals(connectionType)) {
            status.put("local_ip", TelemetryManager.getLocalIpAddress());
        } else {
            status.put("local_ip", JSONObject.NULL);
        }

        boolean notOnlyLaunchable = false;
        if (payload != null) {
            notOnlyLaunchable = payload.optBoolean("not_only_launchable_apps", false);
        }
        status.put("installed_apps", TelemetryManager.getInstalledApps(context, notOnlyLaunchable));

        return status;
    }


    public void enableKioskMode(String packageName) throws Exception {
        if (dpm == null || !dpm.isAdminActive(adminComponent)) {
            throw new SecurityException("Device admin permissions is not enabled.");
        }

        PackageManager pm = context.getPackageManager();
        Intent launchIntent = pm.getLaunchIntentForPackage(packageName);

        if (launchIntent == null) {
            throw new Exception("app " + packageName + "does not have a GUI.");
        }

        disableKioskMode();

        // добавление пакета в белый список Lock Task
        dpm.setLockTaskPackages(adminComponent, new String[]{packageName});

        // отключение статус-бара, кнопки Домой и других чатей интерфейса
        dpm.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);

        // принудительный запуск в режиме Lock Task
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        ActivityOptions options = ActivityOptions.makeBasic();
        options.setLockTaskEnabled(true);

        context.startActivity(launchIntent, options.toBundle());
        SharedPrefsManager.saveKioskPackage(context, packageName);
    }


    public void disableKioskMode() throws Exception {
        if (dpm == null || !dpm.isAdminActive(adminComponent)) {
            throw new SecurityException("Device admin permissions is not enabled.");
        }
        dpm.setLockTaskPackages(adminComponent, new String[]{});
        dpm.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
        SharedPrefsManager.saveKioskPackage(context, null);
    }

    public void sendNotification(JSONObject payload) {
        String title = payload.optString("title", "");
        String body = payload.optString("body", "");

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "mdm_commands_channel";
        NotificationChannel channel = new NotificationChannel(
                channelId,
                "Уведомления администратора",
                NotificationManager.IMPORTANCE_HIGH
        );
        manager.createNotificationChannel(channel);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true);

        manager.notify((int) System.currentTimeMillis(), builder.build());
    }

}