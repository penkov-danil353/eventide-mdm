package ru.eventide.policies.handlers;

import android.app.ActivityOptions;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import ru.eventide.policies.PolicyHandler;
import ru.eventide.utils.AppLogger;
import ru.eventide.utils.SharedPrefsManager;


public class KioskPolicyHandler implements PolicyHandler {
    private final Context context;
    private final DevicePolicyManager dpm;
    private final ComponentName adminComponent;

    public KioskPolicyHandler(Context context, DevicePolicyManager dpm, ComponentName adminComponent) {
        this.context = context;
        this.dpm = dpm;
        this.adminComponent = adminComponent;
    }

    @Override
    public void apply(JSONObject policyJson) throws Exception {
        AppLogger.w(context, "KioskPolicyHandler", policyJson.toString());
        JSONArray packagesArray = policyJson.optJSONArray("allowed_packages");
        String autoStartPackage = policyJson.optString("auto_start_package", "");

        List<String> packagesList = new ArrayList<>();
        if (packagesArray != null) {
            for (int i = 0; i < packagesArray.length(); i++) {
                packagesList.add(packagesArray.getString(i));
            }
        }

        dpm.setLockTaskPackages(adminComponent, packagesList.toArray(new String[0]));
        int features = DevicePolicyManager.LOCK_TASK_FEATURE_NONE;
        if (policyJson.optBoolean("allow_global_actions", false)) {
            features |= DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS;
        }
        dpm.setLockTaskFeatures(adminComponent, features);

        ActivityOptions options = ActivityOptions.makeBasic();
        options.setLockTaskEnabled(true);

        if (!autoStartPackage.isEmpty()) {
            Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(autoStartPackage);

            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

                try {
                    context.startActivity(launchIntent, options.toBundle());
                    SharedPrefsManager.saveKioskPackage(context, autoStartPackage);
                    AppLogger.i(context, "KioskPolicyHandler", "successfully launched: " + autoStartPackage);
                } catch (Exception e) {
                    AppLogger.e(context, "KioskPolicyHandler", "starting activity error: " + e.getMessage());
                }
            } else {
                AppLogger.w(context, "KioskPolicyHandler", "launchIntent is null for package " + autoStartPackage);
                throw new Exception("launchIntent is null for package " + autoStartPackage);
            }
        }
    }

    @Override
    public void clear() throws Exception {
        dpm.setLockTaskPackages(adminComponent, new String[]{});
        dpm.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
        SharedPrefsManager.saveKioskPackage(context, null);
    }
}