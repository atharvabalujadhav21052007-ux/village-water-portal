package in.gov.village.watermanagement;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

public class EmergencyAlertService extends Service {
    private static final String TAG = "GramJalSirenService";
    private static final String EMERGENCY_CHANNEL_ID = "gram_jal_emergency_siren_channel";
    private static final String NOTICE_CHANNEL_ID = "gram_jal_notices_channel";
    private static final String STATUS_CHANNEL_ID = "gram_jal_status_channel";
    private static final String API_URL = "https://villagewatermanagementportal.vercel.app/api/notifications";

    private Handler mainHandler;
    private Thread workerThread;
    private volatile boolean isServiceRunning = true;
    private static MediaPlayer activeMediaPlayer;
    private static Vibrator activeVibrator;
    private static final Set<Long> handledAlertIds = new HashSet<>();
    private boolean isInitialCheck = true;

    @Override
    public void onCreate() {
        super.onCreate();
        isServiceRunning = true;
        mainHandler = new Handler(Looper.getMainLooper());
        createNotificationChannels();
        
        // Start foreground notification immediately
        startForegroundNotification();
        
        // Start dedicated background worker thread
        startPollingWorkerThread();

        // Schedule periodic watchdog alarm
        scheduleWatchdogAlarm();

        Log.d(TAG, "Emergency Alert Background Service Initialized.");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        isServiceRunning = true;
        startForegroundNotification();

        if (intent != null && "STOP_SIREN".equals(intent.getAction())) {
            stopSirenSound();
        }

        if (workerThread == null || !workerThread.isAlive()) {
            startPollingWorkerThread();
        }

        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        Log.d(TAG, "App swiped from recents - Scheduling instant service resurrection.");
        
        try {
            Intent restartServiceIntent = new Intent(getApplicationContext(), EmergencyAlertService.class);
            restartServiceIntent.setPackage(getPackageName());
            PendingIntent restartServicePendingIntent = PendingIntent.getService(
                    getApplicationContext(),
                    1,
                    restartServiceIntent,
                    PendingIntent.FLAG_ONE_SHOT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
            );
            AlarmManager alarmService = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarmService != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmService.setExactAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + 500,
                            restartServicePendingIntent
                    );
                } else {
                    alarmService.setExact(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + 500,
                            restartServicePendingIntent
                    );
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onTaskRemoved: " + e.getMessage());
        }

        super.onTaskRemoved(rootIntent);
    }

    private void scheduleWatchdogAlarm() {
        try {
            Intent alarmIntent = new Intent(getApplicationContext(), SirenAlarmReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    getApplicationContext(),
                    2002,
                    alarmIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
            );
            AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarmManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + 20000,
                            pendingIntent
                    );
                } else {
                    alarmManager.set(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + 20000,
                            pendingIntent
                    );
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error scheduling watchdog: " + e.getMessage());
        }
    }

    private void startForegroundNotification() {
        try {
            Intent openIntent = new Intent(this, MainActivity.class);
            openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pOpen = PendingIntent.getActivity(
                    this,
                    0,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
            );

            Notification foregroundNotif = new NotificationCompat.Builder(this, STATUS_CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Gram Jal Alert Service Active")
                    .setContentText("Monitoring live emergency alerts 24/7 in background")
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setSilent(true)
                    .setOngoing(true)
                    .setContentIntent(pOpen)
                    .build();

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(1001, foregroundNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(1001, foregroundNotif);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in startForegroundNotification: " + e.getMessage());
            try {
                startForeground(1001, new NotificationCompat.Builder(this, STATUS_CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("Gram Jal Monitoring")
                        .build());
            } catch (Exception ignored) {}
        }
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                // 1. High Priority Emergency Alarm Channel
                NotificationChannel emergencyChannel = new NotificationChannel(
                        EMERGENCY_CHANNEL_ID,
                        "Gram Jal Emergency Siren Alerts",
                        NotificationManager.IMPORTANCE_HIGH
                );
                emergencyChannel.setDescription("High Priority Loud Siren Alerts from Gram Panchayat");
                emergencyChannel.enableVibration(true);
                emergencyChannel.setVibrationPattern(new long[]{0, 1000, 300, 1000, 300, 2000});
                emergencyChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                emergencyChannel.setBypassDnd(true);

                Uri alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                if (alertUri != null) {
                    AudioAttributes audioAttributes = new AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                            .build();
                    emergencyChannel.setSound(alertUri, audioAttributes);
                }
                manager.createNotificationChannel(emergencyChannel);

                // 2. Standard Village Notices Channel (For status bar notifications)
                NotificationChannel noticeChannel = new NotificationChannel(
                        NOTICE_CHANNEL_ID,
                        "Gram Jal Village Notices",
                        NotificationManager.IMPORTANCE_HIGH
                );
                noticeChannel.setDescription("Village water announcements and task updates");
                noticeChannel.enableVibration(true);
                noticeChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                manager.createNotificationChannel(noticeChannel);

                // 3. Silent Status Channel
                NotificationChannel statusChannel = new NotificationChannel(
                        STATUS_CHANNEL_ID,
                        "Gram Jal Background Monitor",
                        NotificationManager.IMPORTANCE_LOW
                );
                statusChannel.setSound(null, null);
                statusChannel.enableVibration(false);
                statusChannel.setShowBadge(false);
                manager.createNotificationChannel(statusChannel);
            }
        }
    }

    private void startPollingWorkerThread() {
        if (workerThread != null && workerThread.isAlive()) return;

        workerThread = new Thread(() -> {
            while (isServiceRunning) {
                try {
                    checkEmergencyAlerts();
                } catch (Exception e) {
                    Log.e(TAG, "Polling loop error: " + e.getMessage());
                }

                try {
                    Thread.sleep(2000); // Check every 2 seconds
                } catch (InterruptedException e) {
                    break;
                }
            }
        });
        workerThread.setName("GramJalSirenWorkerThread");
        workerThread.start();
    }

    private void checkEmergencyAlerts() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(API_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android " + Build.VERSION.RELEASE + "; GramJalApp)");

            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
                reader.close();

                JSONObject data = new JSONObject(response.toString());
                if (data.has("notifications")) {
                    JSONArray notifs = data.getJSONArray("notifications");
                    
                    // On initial launch: cache existing alerts so NO sound plays on app open
                    if (isInitialCheck) {
                        for (int i = 0; i < notifs.length(); i++) {
                            JSONObject n = notifs.getJSONObject(i);
                            handledAlertIds.add(n.optLong("id", 0));
                        }
                        isInitialCheck = false;
                        return;
                    }

                    // Process BRAND NEW notifications received while app is running
                    for (int i = 0; i < notifs.length(); i++) {
                        JSONObject n = notifs.getJSONObject(i);
                        boolean isEmergency = n.optBoolean("isEmergency", false);
                        long id = n.optLong("id", 0);
                        String title = n.optString("title", "Village Notice");
                        String message = n.optString("message", "Notice from Gram Panchayat");
                        String soundUrl = n.optString("soundUrl", "");
                        boolean playOnce = n.optBoolean("playOnce", true);

                        if (!handledAlertIds.contains(id)) {
                            handledAlertIds.add(id);
                            if (isEmergency) {
                                triggerNativeEmergencyAlarm(title, message, soundUrl, playOnce);
                            } else {
                                showStatusBarNotification(id, title, message);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Network check error: " + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void showStatusBarNotification(long id, String title, String message) {
        mainHandler.post(() -> {
            try {
                Intent openAppIntent = new Intent(getApplicationContext(), MainActivity.class);
                openAppIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent pendingIntent = PendingIntent.getActivity(
                        getApplicationContext(),
                        (int) id,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
                );

                Notification notification = new NotificationCompat.Builder(getApplicationContext(), NOTICE_CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(title)
                        .setContentText(message)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setContentIntent(pendingIntent)
                        .setAutoCancel(true)
                        .build();

                NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (manager != null) {
                    manager.notify((int) id, notification);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error displaying status bar notification: " + e.getMessage());
            }
        });
    }

    private void triggerNativeEmergencyAlarm(String title, String message, String soundUrl, boolean playOnce) {
        mainHandler.post(() -> {
            try {
                // 1. Wake Up Phone Screen
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    PowerManager.WakeLock wl = pm.newWakeLock(
                            PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                            "GramJal:EmergencySirenWakeLock"
                    );
                    wl.acquire(30000); // 30 seconds wake lock
                }

                // 2. Set Volume to MAXIMUM on Alarm Stream & Music Stream
                AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                if (audioManager != null) {
                    try {
                        int maxAlarmVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarmVol, 0);

                        int maxMusicVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxMusicVol, 0);
                    } catch (Exception ignored) {}
                }

                // 3. Play Custom Sound from URL or local sound pack (Plays EXACTLY ONCE!)
                stopSirenSound();
                activeMediaPlayer = new MediaPlayer();

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    activeMediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                            .build());
                } else {
                    activeMediaPlayer.setAudioStreamType(AudioManager.STREAM_ALARM);
                }

                if (soundUrl != null && !soundUrl.isEmpty() && soundUrl.startsWith("http")) {
                    activeMediaPlayer.setDataSource(soundUrl);
                    activeMediaPlayer.prepareAsync();
                    activeMediaPlayer.setOnPreparedListener(mp -> {
                        mp.setLooping(!playOnce);
                        mp.start();
                    });
                } else {
                    try {
                        activeMediaPlayer = MediaPlayer.create(getApplicationContext(), R.raw.emergency_siren);
                    } catch (Exception e) {
                        Uri alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                        if (alertUri == null) alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
                        activeMediaPlayer = new MediaPlayer();
                        activeMediaPlayer.setDataSource(getApplicationContext(), alertUri);
                        activeMediaPlayer.prepare();
                    }
                    if (activeMediaPlayer != null) {
                        activeMediaPlayer.setLooping(!playOnce);
                        activeMediaPlayer.start();
                    }
                }

                if (activeMediaPlayer != null) {
                    // Auto-stop as soon as it completes 1 cycle!
                    activeMediaPlayer.setOnCompletionListener(mp -> {
                        stopSirenSound();
                    });
                }

                // 4. Hardware Vibration (single wave if playOnce)
                activeVibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (activeVibrator != null && activeVibrator.hasVibrator()) {
                    long[] pattern = {0, 1000, 300, 1000, 300, 1000};
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        activeVibrator.vibrate(VibrationEffect.createWaveform(pattern, playOnce ? -1 : 0));
                    } else {
                        activeVibrator.vibrate(pattern, playOnce ? -1 : 0);
                    }
                }

                // 5. AUTO-OPEN THE APP IMMEDIATELY ON PHONE SCREEN!
                Intent autoOpenApp = new Intent(getApplicationContext(), MainActivity.class);
                autoOpenApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                autoOpenApp.putExtra("EMERGENCY_ALERT_AUTO_OPEN", true);
                autoOpenApp.putExtra("ALERT_TITLE", title);
                autoOpenApp.putExtra("ALERT_MESSAGE", message);
                startActivity(autoOpenApp);

                // 6. Heads-Up Fullscreen Notification in Status Bar
                PendingIntent pendingIntent = PendingIntent.getActivity(
                        getApplicationContext(),
                        0,
                        autoOpenApp,
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
                );

                Intent stopIntent = new Intent(getApplicationContext(), EmergencyAlertService.class);
                stopIntent.setAction("STOP_SIREN");
                PendingIntent stopPendingIntent = PendingIntent.getService(
                        getApplicationContext(),
                        1,
                        stopIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
                );

                Notification notification = new NotificationCompat.Builder(getApplicationContext(), EMERGENCY_CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("🚨 EMERGENCY: " + title)
                        .setContentText(message)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setContentIntent(pendingIntent)
                        .setFullScreenIntent(pendingIntent, true)
                        .setAutoCancel(true)
                        .setOngoing(true)
                        .addAction(android.R.drawable.ic_lock_idle_alarm, "🔕 STOP SIREN", stopPendingIntent)
                        .addAction(android.R.drawable.ic_menu_view, "📱 OPEN APP", pendingIntent)
                        .build();

                NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (manager != null) {
                    manager.notify(9999, notification);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error triggering emergency alarm: " + e.getMessage());
            }
        });
    }

    public static void stopSirenSound() {
        try {
            if (activeMediaPlayer != null) {
                if (activeMediaPlayer.isPlaying()) {
                    activeMediaPlayer.stop();
                }
                activeMediaPlayer.release();
                activeMediaPlayer = null;
            }
            if (activeVibrator != null) {
                activeVibrator.cancel();
                activeVibrator = null;
            }
        } catch (Exception e) {
            // Ignore cleanup errors
        }
    }

    @Override
    public void onDestroy() {
        isServiceRunning = false;
        if (workerThread != null) {
            workerThread.interrupt();
        }
        stopSirenSound();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
