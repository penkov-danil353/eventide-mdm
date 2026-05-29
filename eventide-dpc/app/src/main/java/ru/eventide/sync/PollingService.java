package ru.eventide.sync;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import ru.eventide.utils.AppLogger;


public class PollingService extends Service {

    private static final String TAG = "PollingService";
    private static final String CHANNEL_ID = "mdm_agent_channel";
    private static final int NOTIFICATION_ID = 1;
    private static final int POLLING_INTERVAL_SECONDS = 60;

    private ScheduledExecutorService scheduler;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("mdm")
                .setContentText("Синхронизация с сервером...")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        startForeground(NOTIFICATION_ID, notification);
        startPolling();
        return START_STICKY; // перезапуск при нехватке памяти
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        Log.d(TAG, "stopped");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID,
                "MDM Agent",
                NotificationManager.IMPORTANCE_LOW
        );
        serviceChannel.setDescription("Канал фоновой синхронизации");
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(serviceChannel);
        }
    }

    private void startPolling() {
        if (scheduler == null || scheduler.isShutdown()) {
            scheduler = Executors.newSingleThreadScheduledExecutor();
            scheduler.scheduleWithFixedDelay(this::executeCycle, 0, POLLING_INTERVAL_SECONDS, TimeUnit.SECONDS);
        }
        AppLogger.d(getApplicationContext(), TAG, "polling started");
    }

    private void executeCycle() {
        AppLogger.d(getApplicationContext(), TAG, "executeCycle");
        new SyncEngine(this).executeSyncCycle();
    }
}
