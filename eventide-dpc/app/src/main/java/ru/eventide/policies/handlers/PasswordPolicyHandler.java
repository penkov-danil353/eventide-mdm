package ru.eventide.policies.handlers;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;

import org.json.JSONObject;

import ru.eventide.policies.PolicyHandler;
import ru.eventide.utils.AppLogger;


public class PasswordPolicyHandler implements PolicyHandler {
    private final String TAG = "PasswordPolicyHandler";
    private static final String CHANNEL_ID = "mdm_security_channel";
    private final Context context;
    private final DevicePolicyManager dpm;
    private final ComponentName adminComponent;

    public PasswordPolicyHandler(Context context, DevicePolicyManager dpm, ComponentName adminComponent) {
        this.context = context;
        this.dpm = dpm;
        this.adminComponent = adminComponent;
    }

    @Override
    public void apply(JSONObject policyJson) throws Exception {
        clear();

        if (policyJson.has("minimum_length")) {
            dpm.setPasswordMinimumLength(adminComponent, policyJson.getInt("minimum_length"));
        }

        if (policyJson.has("max_failed_passwords_for_wipe")) {
            int value = policyJson.getInt("max_failed_passwords_for_wipe");
            if (value > 0) {
                dpm.setMaximumFailedPasswordsForWipe(adminComponent, value);
            }
        }

        if (policyJson.has("complexity")) {
            int quality = DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED;
            String complexityStr = policyJson.getString("complexity");

            switch (complexityStr.toUpperCase()) {
                case "LOW":
                    quality = DevicePolicyManager.PASSWORD_COMPLEXITY_LOW;
                    break;
                case "MEDIUM":
                    quality = DevicePolicyManager.PASSWORD_COMPLEXITY_MEDIUM;
                    break;
                case "HIGH":
                    quality = DevicePolicyManager.PASSWORD_COMPLEXITY_HIGH;
                    break;
            }
            dpm.setPasswordQuality(adminComponent, quality);
        }

        if (!dpm.isActivePasswordSufficient()) {
            AppLogger.w(this.context, TAG, "current password doesn't meet policy requirements");
            promptUserToSetPassword();
        }
    }

    @Override
    public void clear() throws Exception {
        dpm.setPasswordMinimumLength(adminComponent, 0);
        dpm.setMaximumFailedPasswordsForWipe(adminComponent, 0);
        dpm.setPasswordQuality(adminComponent, DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED);
    }

    private void promptUserToSetPassword() {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Требования безопасности",
                NotificationManager.IMPORTANCE_HIGH
        );
        manager.createNotificationChannel(channel);

        Intent intent = new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("Требуется действие")
                .setContentText("Необходимо обновить пароль экрана блокировки. Нажмите для настройки.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setOngoing(true)  // запрет смахивания
                .setAutoCancel(true);

        manager.notify(2, builder.build());
    }
}
