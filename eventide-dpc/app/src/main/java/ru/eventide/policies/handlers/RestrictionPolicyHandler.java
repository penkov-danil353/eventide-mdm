package ru.eventide.policies.handlers;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.UserManager;

import org.json.JSONArray;
import org.json.JSONObject;

import ru.eventide.policies.PolicyHandler;


public class RestrictionPolicyHandler implements PolicyHandler {
    private final Context context;
    private final DevicePolicyManager dpm;
    private final ComponentName adminComponent;

    private static final String[] ALL_RESTRICTIONS = {
            UserManager.DISALLOW_FACTORY_RESET,
            UserManager.DISALLOW_CONFIG_WIFI,
            UserManager.DISALLOW_CONFIG_BLUETOOTH,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_USB_FILE_TRANSFER
    };

    public RestrictionPolicyHandler(Context context, DevicePolicyManager dpm, ComponentName adminComponent) {
        this.context = context;
        this.dpm = dpm;
        this.adminComponent = adminComponent;
    }

    @Override
    public void apply(JSONObject policyJson) throws Exception {
        clear();

        if (policyJson.has("camera_disabled")) {
            dpm.setCameraDisabled(adminComponent, policyJson.getBoolean("camera_disabled"));
        }

        if (policyJson.has("screen_capture_disabled")) {
            dpm.setScreenCaptureDisabled(adminComponent, policyJson.getBoolean("screen_capture_disabled"));
        }

        JSONArray userRestrictions = policyJson.optJSONArray("user_restrictions");
        if (userRestrictions != null) {
            for (int i = 0; i < userRestrictions.length(); i++) {
                String restriction = userRestrictions.getString(i);
                dpm.addUserRestriction(adminComponent, restriction);
            }
        }

    }

    @Override
    public void clear() throws Exception {
        dpm.setCameraDisabled(adminComponent, false);
        dpm.setScreenCaptureDisabled(adminComponent, false);

        for (String restriction : ALL_RESTRICTIONS) {
            dpm.clearUserRestriction(adminComponent, restriction);
        }
    }
}
