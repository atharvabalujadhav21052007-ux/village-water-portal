package in.gov.village.watermanagement;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

public class SirenAlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "GramJalAlarmReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Watchdog Alarm triggered: Ensuring EmergencyAlertService is alive.");
        try {
            Intent serviceIntent = new Intent(context, EmergencyAlertService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error restarting service: " + e.getMessage());
        }
    }
}
