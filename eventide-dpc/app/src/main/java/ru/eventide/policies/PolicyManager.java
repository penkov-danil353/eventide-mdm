package ru.eventide.policies;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import ru.eventide.MdmDeviceAdminReceiver;
import ru.eventide.policies.handlers.KioskPolicyHandler;
import ru.eventide.policies.handlers.PasswordPolicyHandler;
import ru.eventide.policies.handlers.RestrictionPolicyHandler;
import ru.eventide.utils.AppLogger;
import ru.eventide.utils.MicsUtils;
import ru.eventide.utils.SharedPrefsManager;


public class PolicyManager {
    private static final String TAG = "PolicyManager";

    private final Context context;
    private final DevicePolicyManager dpm;
    private final ComponentName adminComponent;

    private final RestrictionPolicyHandler restrictionHandler;
    private final PasswordPolicyHandler passwordHandler;
    private final KioskPolicyHandler kioskHandler;

    public PolicyManager(Context context) {
        this.context = context.getApplicationContext();
        this.dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        this.adminComponent = new ComponentName(context, MdmDeviceAdminReceiver.class);

        this.restrictionHandler = new RestrictionPolicyHandler(context, dpm, adminComponent);
        this.passwordHandler = new PasswordPolicyHandler(context, dpm, adminComponent);
        this.kioskHandler = new KioskPolicyHandler(context, dpm, adminComponent);
    }

    public PolicyApplyResult applyConfiguration(JSONObject newConfig) {
        PolicyApplyResult result = new PolicyApplyResult();
        JSONArray errors = new JSONArray();

        JSONObject oldConfig = new JSONObject();
        try {
            String savedConfigStr = SharedPrefsManager.getCurrentPolicy(context);
            if (savedConfigStr != null) {
                oldConfig = new JSONObject(savedConfigStr);
            }
        } catch (Exception e) {
            AppLogger.e(context, TAG, "Failed to parse old configuration", e);
        }

        applyCategory("restrictions", newConfig, oldConfig, restrictionHandler, errors);
        applyCategory("password_policy", newConfig, oldConfig, passwordHandler, errors);
        applyCategory("kiosk_mode", newConfig, oldConfig, kioskHandler, errors);

        SharedPrefsManager.saveCurrentPolicy(context, newConfig.toString());

        result.policyHash = MicsUtils.calculateHash(newConfig);
        result.errors = errors;
        result.success = errors.length() == 0;

        return result;
    }

    private void applyCategory(
            String categoryKey, JSONObject newConfig, JSONObject oldConfig, PolicyHandler handler,
            JSONArray errorsCollector
    ) {
        try {
            boolean hasNew = newConfig.has(categoryKey) && !newConfig.isNull(categoryKey);
            boolean hasOld = oldConfig.has(categoryKey) && !oldConfig.isNull(categoryKey);

            if (hasNew) {
                handler.apply(newConfig.getJSONObject(categoryKey));
            } else if (hasOld) {
                // в случае удаления политики из конфигурации, её настройки должны быть сброшены
                handler.clear();
            }
        } catch (Exception e) {
            AppLogger.e(context, TAG, "Error applying policy category: " + categoryKey, e);
            try {
                JSONObject errorObj = new JSONObject();
                errorObj.put("category", categoryKey);
                errorObj.put("error", e.getMessage());
                errorsCollector.put(errorObj);
            } catch (JSONException ignored) {}
        }
    }

    public static class PolicyApplyResult {
        public boolean success;
        public String policyHash;
        public JSONArray errors;
    }
}
