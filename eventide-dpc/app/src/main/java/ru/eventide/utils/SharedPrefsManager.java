package ru.eventide.utils;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;


public class SharedPrefsManager {

    private static final String PREFS_NAME = "eventide";
    private static final String KEY_TOKEN = "auth_token";
    private static final String KEY_KIOSK_PACKAGE = "kiosk_package";
    private static final String KEY_PENDING_REPORTS = "pending_reports";
    private static final String KEY_CURRENT_POLICY = "current_policy";
    private static final String KEY_ENROLL_TOKEN = "enroll_token";
    private static final String KEY_SERVER_URL = "server_url";
    private static final String KEY_POLICY_ERRORS = "policy_errors";

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static void saveToken(Context context, String token) {
        getPrefs(context).edit().putString(KEY_TOKEN, token).apply();
    }

    public static String getToken(Context context) {
        return getPrefs(context).getString(KEY_TOKEN, null);
    }

    public static void clearToken(Context context) {
        getPrefs(context).edit().remove(KEY_TOKEN).apply();
    }

    public static void saveKioskPackage(Context context, String packageName) {
        getPrefs(context).edit().putString(KEY_KIOSK_PACKAGE, packageName).apply();
    }

    public static String getKioskPackage(Context context) {
        return getPrefs(context).getString(KEY_KIOSK_PACKAGE, null);
    }

    public static void savePendingReports(Context context, JSONArray reportsArray) {
        if (reportsArray == null || reportsArray.length() == 0) {
            return;
        }
        JSONArray existingReports = getPendingReports(context);
        if (existingReports != null) {
            for (int i = 0; i < reportsArray.length(); i++) {
                try {
                    existingReports.put(reportsArray.getJSONObject(i));
                } catch (JSONException ignored) {
                }
            }
            getPrefs(context).edit().putString(KEY_PENDING_REPORTS, existingReports.toString()).apply();
        } else {
            getPrefs(context).edit().putString(KEY_PENDING_REPORTS, reportsArray.toString()).apply();
        }
    }

    public static JSONArray getPendingReports(Context context) {
        String jsonString = getPrefs(context).getString(KEY_PENDING_REPORTS, null);
        if (jsonString != null) {
            try {
                return new JSONArray(jsonString);
            } catch (JSONException e) {
                return null;
            }
        }
        return null;
    }

    public static void clearPendingReports(Context context) {
        getPrefs(context).edit().remove(KEY_PENDING_REPORTS).apply();
    }

    public static void saveCurrentPolicy(Context context, String policy) {
        getPrefs(context).edit().putString(KEY_CURRENT_POLICY, policy).apply();
    }

    public static String getCurrentPolicy(Context context) {
        return getPrefs(context).getString(KEY_CURRENT_POLICY, null);
    }

    public static void saveEnrollmentToken(Context context, String token) {
        getPrefs(context).edit().putString(KEY_ENROLL_TOKEN, token).apply();
    }

    public static String getEnrollmentToken(Context context) {
        return getPrefs(context).getString(KEY_ENROLL_TOKEN, null);
    }

    public static void saveServerURL(Context context, String url) {
        getPrefs(context).edit().putString(KEY_SERVER_URL, url).apply();
    }

    public static String getServerURL(Context context) {
        return getPrefs(context).getString(KEY_SERVER_URL, null);
    }

    public static void savePolicyErrors(Context context, JSONArray errorsArray) {
        if (errorsArray == null || errorsArray.length() == 0) {
            return;
        }
        JSONArray existingErrors = getPendingPolicyErrors(context);
        if (existingErrors != null) {
            for (int i = 0; i < errorsArray.length(); i++) {
                try {
                    existingErrors.put(errorsArray.getJSONObject(i));
                } catch (JSONException ignored) {
                }
            }
            getPrefs(context).edit().putString(KEY_POLICY_ERRORS, existingErrors.toString()).apply();
        } else {
            getPrefs(context).edit().putString(KEY_POLICY_ERRORS, errorsArray.toString()).apply();
        }
    }

    public static JSONArray getPendingPolicyErrors(Context context) {
        String jsonString = getPrefs(context).getString(KEY_POLICY_ERRORS, null);
        if (jsonString != null) {
            try {
                return new JSONArray(jsonString);
            } catch (JSONException e) {
                return null;
            }
        }
        return null;
    }

    public static void clearPendingPolicyErrors(Context context) {
        getPrefs(context).edit().remove(KEY_POLICY_ERRORS).apply();
    }
}
