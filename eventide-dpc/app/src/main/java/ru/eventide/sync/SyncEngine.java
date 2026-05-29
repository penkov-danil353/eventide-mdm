package ru.eventide.sync;

import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Objects;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import ru.eventide.commands.CommandResult;
import ru.eventide.commands.CommandRouter;
import ru.eventide.commands.DeviceController;
import ru.eventide.policies.PolicyManager;
import ru.eventide.utils.AppLogger;
import ru.eventide.utils.SharedPrefsManager;
import ru.eventide.utils.TelemetryManager;


public class SyncEngine {
    private static final String TAG = "SyncEngine";
    private final Context context;
    private final String SERVER_URL;
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    private OkHttpClient httpClient;
    private final CommandRouter commandRouter;
    private final PolicyManager policyManager;

    public SyncEngine(@NonNull Context context) {
        this.context = context;
        commandRouter = new CommandRouter(context);
        policyManager = new PolicyManager(context);
        SERVER_URL = SharedPrefsManager.getServerURL(context);
        initializeHttpClient(context);
    }

    private void initializeHttpClient(Context context) {
        httpClient = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    String token = SharedPrefsManager.getToken(context);

                    if (token != null) {
                        Request authorizedRequest = original.newBuilder()
                                .header("Authorization", "Bearer " + token)
                                .build();
                        return chain.proceed(authorizedRequest);
                    }
                    return chain.proceed(original);
                })
                .build();
    }


    private boolean enrollDevice() {
        AppLogger.i(context, TAG, "enrollDevice start");

        String enrollmentToken = SharedPrefsManager.getEnrollmentToken(context);
        if (enrollmentToken == null || enrollmentToken.isEmpty()) {
            AppLogger.e(context, TAG, "no enrollment token found", null);
            return false;
        }

        try {
            JSONObject payload = new JSONObject();
            payload.put("identifiers", TelemetryManager.getIdentifiers(context));
            payload.put("model", Build.MANUFACTURER + " " + Build.MODEL);
            payload.put("os_version", Build.VERSION.RELEASE);
            payload.put("enrollment_token", enrollmentToken);

            RequestBody body = RequestBody.create(payload.toString(), JSON_MEDIA_TYPE);
            HttpUrl url = Objects.requireNonNull(HttpUrl.parse(SERVER_URL)).newBuilder()
                    .addPathSegments("api/v1/enroll")
                    .build();

            Request request = new Request.Builder().url(url).post(body).build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful()) {
                    JSONObject jsonResponse = new JSONObject(response.body().string());
                    String token = jsonResponse.optString("token");

                    if (!token.isEmpty()) {
                        SharedPrefsManager.saveToken(context, token);
                        AppLogger.i(context, TAG, "enrollDevice success");
                        initializeHttpClient(context);
                        return true;
                    }
                }
                AppLogger.w(context, TAG, "enrollDevice error, code: " + response.code());
            }
        } catch (Exception e) {
            AppLogger.e(context, TAG, "enrollDevice network error", e);
        }
        return false;
    }

    synchronized public boolean executeSyncCycle() {
        AppLogger.d(context, TAG, "executeSyncCycle start");
        try {
            String token = SharedPrefsManager.getToken(context);
            if (token == null || token.isEmpty()) {
                boolean enrolled = enrollDevice();
                if (!enrolled) {
                    return false;
                }
            }

            JSONObject payload = new JSONObject();

            JSONArray pendingReports = SharedPrefsManager.getPendingReports(context);
            payload.put("reports", pendingReports != null ? pendingReports : new JSONArray());

            JSONArray policyErrors = SharedPrefsManager.getPendingPolicyErrors(context);
            payload.put("policy_errors", policyErrors != null ? policyErrors : new JSONArray());

            DeviceController dc = new DeviceController(context);
            JSONObject telemetry = dc.getDeviceStatus(payload);
            payload.put("telemetry", telemetry);

            String policyHash = dc.getCurrentPolicyHash();
            payload.put("policy_hash", policyHash);

            RequestBody body = RequestBody.create(payload.toString(), JSON_MEDIA_TYPE);
            HttpUrl url = Objects.requireNonNull(HttpUrl.parse(SERVER_URL)).newBuilder()
                    .addPathSegments("api/v1/sync")
                    .build();

            Request request = new Request.Builder().url(url).post(body).build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    if (response.code() == 401 || response.code() == 403) {
                        SharedPrefsManager.clearToken(context);
                    }
                    AppLogger.w(context, TAG, "Server error: " + response.code());
                    return false;
                }

                SharedPrefsManager.clearPendingReports(context);
                SharedPrefsManager.clearPendingPolicyErrors(context);

                try (ResponseBody responseBody = response.body()) {
                    JSONObject jsonResponse = new JSONObject(responseBody.string());
                    if (!jsonResponse.isNull("commands")) {
                        processServerCommands(jsonResponse.getJSONArray("commands"));
                    }
                    if (!jsonResponse.isNull("policy")) {
                        processServerPolicy(jsonResponse.getJSONObject("policy"));
                    }
                }
                AppLogger.d(context, TAG, "executeSyncCycle success");
                return true;
            }
        } catch (Exception e) {
            AppLogger.e(context, TAG, "executeSyncCycle error", e);
            return false;
        }
    }

    private void processServerCommands(JSONArray commandsArray) {
        try {
            if (commandsArray == null || commandsArray.length() == 0) {
                AppLogger.d(context, TAG, "No new commands received");
                return;
            }

            JSONArray resultsArray = new JSONArray();

            for (int i = 0; i < commandsArray.length(); i++) {
                JSONObject commandObj = commandsArray.getJSONObject(i);
                String commandId = commandObj.optString("command_id");
                String commandType = commandObj.optString("type");
                JSONObject payload = commandObj.isNull("payload") ? new JSONObject() : commandObj.optJSONObject("payload");

                AppLogger.d(context, TAG, "Received command: " + commandType + " (ID: " + commandId + ")");

                CommandResult result = commandRouter.routeCommand(commandId, commandType, payload);

                JSONObject resultObj = new JSONObject();
                resultObj.put("command_id", result.commandId);
                resultObj.put("status", result.status);
                resultObj.put("error_message", result.errorMessage == null ? JSONObject.NULL : result.errorMessage);
                resultObj.put("executed_at", System.currentTimeMillis() / 1000L);

                resultsArray.put(resultObj);
            }

            SharedPrefsManager.savePendingReports(context, resultsArray);

        } catch (JSONException e) {
            AppLogger.e(context, TAG, "JSON parsing error", e);
        }
    }

    private void processServerPolicy(JSONObject json) {
        PolicyManager.PolicyApplyResult result = policyManager.applyConfiguration(json);
        if (!result.success && result.errors != null && result.errors.length() > 0) {
            SharedPrefsManager.savePolicyErrors(context, result.errors);
        }
    }
}
