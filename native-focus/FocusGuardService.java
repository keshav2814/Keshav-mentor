package com.keshav.mentor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class FocusGuardService extends Service {
    public static boolean isFocusActive = false;
    public static Set<String> allowedPackages = new HashSet<>();
    private Handler handler;
    private Runnable checkRunnable;
    private static final String CHANNEL_ID = "FocusGuardChannel";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notification = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Keshav Mentor: Strict Focus Active")
                .setContentText("Sirf selected apps hi allow hain.")
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .build();
        }
        startForeground(101, notification);

        handler = new Handler(Looper.getMainLooper());
        checkRunnable = new Runnable() {
            @Override
            public void run() {
                if (isFocusActive) {
                    checkForegroundApp();
                    handler.postDelayed(this, 600);
                } else {
                    stopSelf();
                }
            }
        };
        handler.post(checkRunnable);
    }

    private void checkForegroundApp() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        long time = System.currentTimeMillis();
        UsageEvents events = usm.queryEvents(time - 2000, time);
        UsageEvents.Event event = new UsageEvents.Event();
        String currentApp = "";

        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                currentApp = event.getPackageName();
            }
        }

        if (!currentApp.isEmpty()
            && !currentApp.equals(getPackageName())
            && !allowedPackages.contains(currentApp)
            && !currentApp.contains("launcher")
            && !currentApp.equals("com.android.systemui")) {

            Intent lockIntent = new Intent(this, MainActivity.class);
            lockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            lockIntent.putExtra("BLOCKED_APP", currentApp);
            startActivity(lockIntent);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra("ALLOWED_LIST")) {
            ArrayList<String> list = intent.getStringArrayListExtra("ALLOWED_LIST");
            allowedPackages.clear();
            if (list != null) allowedPackages.addAll(list);
            allowedPackages.add(getPackageName());
        }
        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID, "Strict Focus Guard", NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(serviceChannel);
        }
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
