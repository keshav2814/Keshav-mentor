package com.keshav.mentor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

public class FocusGuardService extends Service {
    public static boolean isRunning = false;
    public static boolean nightCurfewEnabled = true;
    public static Set<String> allowedPackages = new HashSet<>();
    private Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private View blockOverlay;
    private boolean isOverlayShown = false;

    private final Runnable checkTask = new Runnable() {
        @Override
        public void run() {
            if (!isRunning && !isNightCurfewTime()) {
                removeOverlay();
                handler.postDelayed(this, 1000);
                return;
            }
            String currentApp = getForegroundApp();
            if (currentApp != null && !currentApp.isEmpty()) {
                boolean isSelf = currentApp.equals(getPackageName());
                boolean isSystemUi = currentApp.contains("systemui") || currentApp.contains("launcher") || currentApp.contains("settings") || currentApp.contains("dialer") || currentApp.contains("phone");
                boolean isAllowed = allowedPackages.contains(currentApp);

                // Apne app ke andar koi overlay nahi aayega -> Guru Mantra (Gemini) visible rahega
                if (isSelf || isSystemUi || (isRunning && isAllowed)) {
                    removeOverlay();
                } else if (isRunning || (isNightCurfewTime() && isDistractingApp(currentApp))) {
                    showBlockOverlay();
                }
            }
            handler.postDelayed(this, 800);
        }
    };

    private boolean isNightCurfewTime() {
        if (!nightCurfewEnabled) return false;
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int minute = cal.get(Calendar.MINUTE);
        return (hour == 23 && minute >= 30) || (hour >= 0 && hour < 5);
    }

    private boolean isDistractingApp(String pkg) {
        String p = pkg.toLowerCase();
        return p.contains("instagram") || p.contains("facebook") || p.contains("snapchat") ||
               p.contains("youtube") || p.contains("chrome") || p.contains("browser") ||
               p.contains("game") || p.contains("pubg") || p.contains("freefire") ||
               p.contains("telegram") || p.contains("reddit") || p.contains("twitter");
    }

    private String getForegroundApp() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        long time = System.currentTimeMillis();
        List<UsageStats> appList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 10000, time);
        if (appList != null && !appList.isEmpty()) {
            SortedMap<Long, UsageStats> sortedMap = new TreeMap<>();
            for (UsageStats usageStats : appList) {
                sortedMap.put(usageStats.getLastTimeUsed(), usageStats);
            }
            if (!sortedMap.isEmpty()) {
                return sortedMap.get(sortedMap.lastKey()).getPackageName();
            }
        }
        return "";
    }

    private void showBlockOverlay() {
        if (isOverlayShown || !Settings.canDrawOverlays(this)) return;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#F50A0E1A"));
        layout.setPadding(60, 60, 60, 60);

        TextView title = new TextView(this);
        title.setText(isRunning ? "🔒 STRICT FOCUS MODE ON" : "🌙 NIGHT DETOX SHIELD");
        title.setTextColor(Color.parseColor("#FFD700"));
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);

        TextView msg = new TextView(this);
        msg.setText("\nYeh app abhi block hai.\nApne lakshya par dhyan dein — GATE & Career aapka intezaar kar rahe hain!\n");
        msg.setTextColor(Color.WHITE);
        msg.setTextSize(16);
        msg.setGravity(Gravity.CENTER);

        Button backBtn = new Button(this);
        backBtn.setText("Wapas Study App Mein Jayein");
        backBtn.setBackgroundColor(Color.parseColor("#00E676"));
        backBtn.setTextColor(Color.BLACK);
        backBtn.setOnClickListener(v -> {
            removeOverlay();
            Intent launchIntent = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launchIntent);
            }
        });

        layout.addView(title);
        layout.addView(msg);
        layout.addView(backBtn);

        int layoutFlag = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );

        blockOverlay = layout;
        windowManager.addView(blockOverlay, params);
        isOverlayShown = true;
    }

    private void removeOverlay() {
        if (isOverlayShown && windowManager != null && blockOverlay != null) {
            try {
                windowManager.removeView(blockOverlay);
            } catch (Exception ignored) {}
            blockOverlay = null;
            isOverlayShown = false;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("focus_guard", "Keshav Focus Guard", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            Notification notif = new Notification.Builder(this, "focus_guard")
                    .setContentTitle("Keshav Personal Mentor")
                    .setContentText("Focus & Detox Shield Active")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .build();
            startForeground(101, notif);
        }
        handler.removeCallbacks(checkTask);
        handler.post(checkTask);
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        removeOverlay();
        handler.removeCallbacks(checkTask);
        super.onDestroy();
    }
}
