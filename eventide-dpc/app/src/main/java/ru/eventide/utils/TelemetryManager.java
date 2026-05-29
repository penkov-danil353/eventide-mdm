package ru.eventide.utils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.List;

public class TelemetryManager {

    static String TAG = "DeviceInfo";

    public static String getNetworkType(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            Network activeNetwork = cm.getActiveNetwork();
            if (activeNetwork != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(activeNetwork);
                if (caps != null) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        return "Wi-Fi";
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        return "Cellular";
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        return "Ethernet";
                    } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        return "VPN";
                    }
                }
            }
        }
        return "Undefined";
    }

    public static String getLocalIpAddress() {
        try {
            for (Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces(); en.hasMoreElements();) {
                NetworkInterface intf = en.nextElement();
                for (Enumeration<InetAddress> enumIpAddr = intf.getInetAddresses(); enumIpAddr.hasMoreElements();) {
                    InetAddress inetAddress = enumIpAddr.nextElement();
                    if (!inetAddress.isLoopbackAddress() && inetAddress instanceof Inet4Address) {
                        return inetAddress.getHostAddress();
                    }
                }
            }
        } catch (SocketException ex) {
            Log.e(TAG, "error getting IP address: ", ex);
        }
        return null;
    }

    public static JSONArray getInstalledApps(Context context, boolean notOnlyLaunchable) {
        JSONArray appsArray = new JSONArray();
        PackageManager pm = context.getPackageManager();

        if (pm == null) return appsArray;

        List<PackageInfo> packages = pm.getInstalledPackages(0);

        for (PackageInfo packageInfo : packages) {
            try {
                if (!notOnlyLaunchable && (pm.getLaunchIntentForPackage(packageInfo.packageName) == null)) {
                    continue;
                }

                JSONObject appObj = new JSONObject();
                ApplicationInfo appInfo = packageInfo.applicationInfo;

                appObj.put("package_name", packageInfo.packageName);
                appObj.put("app_name", appInfo != null ? appInfo.loadLabel(pm).toString() : packageInfo.packageName);
                appObj.put("version_name", packageInfo.versionName == null ? "unknown" : packageInfo.versionName);
                appObj.put("version_code", packageInfo.getLongVersionCode());

                boolean isSystemApp = appInfo != null && (appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                appObj.put("is_system", isSystemApp);

                appsArray.put(appObj);
            } catch (Exception e) {
                AppLogger.e(context, TAG, "error processing package: " + packageInfo.packageName, e);
            }
        }

        return appsArray;
    }

    @SuppressLint({"MissingPermission"})
    private static String getImei(Context context) {
        String imei = null;
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null) {
                imei = tm.getImei();
            }
        } catch (SecurityException | NoSuchMethodError ignored) {
        }
        return imei;
    }

    @SuppressLint({"MissingPermission"})
    private static String getSerialNumber() {
        String serialNubmer = null;
        try {
            serialNubmer = Build.getSerial();
        } catch (SecurityException ignored) {
        }
        return serialNubmer;
    }

    @SuppressLint({"HardwareIds"})
    private static String getAndroidId(Context context) {
        return Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ANDROID_ID);
    }

    public static JSONObject getIdentifiers(Context context) {
        JSONObject result = new JSONObject();
        try {
            result.put("imei", getImei(context));
            result.put("serial_number", getSerialNumber());
            result.put("android_id", getAndroidId(context));
        } catch (JSONException ignored) {}
        AppLogger.d(context, TAG, "getIdentifiers success: " + result);
        return result;
    }
}
