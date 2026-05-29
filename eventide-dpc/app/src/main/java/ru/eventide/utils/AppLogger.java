package ru.eventide.utils;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class AppLogger {

    public static void i(Context context, String tag, String message) {
        Log.i(tag, message);
        sendBroadcast(context, tag + ": " + message);
    }

    public static void e(Context context, String tag, String message) {
        Log.e(tag, message);
        sendBroadcast(context, "ERROR " + tag + ": " + message);
    }

    public static void e(Context context, String tag, String message, Throwable throwable) {
        Log.e(tag, message, throwable);
        sendBroadcast(context, "ERROR " + tag + ": " + message);
    }

    public static void w(Context context, String tag, String message) {
        Log.w(tag, message);
        sendBroadcast(context, "WARN " + tag + ": " + message);
    }

    public static void d(Context context, String tag, String message) {
        Log.d(tag, message);
        sendBroadcast(context, "DEBUG: " + tag + ": " + message);
    }

    private static void sendBroadcast(Context context, String fullMessage) {
        if (context == null) return;
        Intent intent = new Intent("ru.eventide.UPDATE_LOG");
        intent.putExtra("log_message", fullMessage);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);
    }
}
