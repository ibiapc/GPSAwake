package com.tanatos.naodurmanoponto;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.webkit.JavascriptInterface;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class AlarmBridge {
    private static final int REQ_PERMISSIONS = 2001;
    private final Activity activity;

    public AlarmBridge(Activity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public String startService(double lat, double lng, double radiusMeters, String targetName) {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions();
            return "NEED_LOCATION_PERMISSION";
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                    activity,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_PERMISSIONS
            );
        }

        Intent intent = new Intent(activity, LocationAlarmService.class);
        intent.setAction(LocationAlarmService.ACTION_START);
        intent.putExtra(LocationAlarmService.EXTRA_LAT, lat);
        intent.putExtra(LocationAlarmService.EXTRA_LNG, lng);
        intent.putExtra(LocationAlarmService.EXTRA_RADIUS, radiusMeters);
        intent.putExtra(LocationAlarmService.EXTRA_NAME, targetName);
        ContextCompat.startForegroundService(activity, intent);
        return "STARTED";
    }

    @JavascriptInterface
    public void stopService() {
        Intent intent = new Intent(activity, LocationAlarmService.class);
        intent.setAction(LocationAlarmService.ACTION_STOP);
        activity.startService(intent);
    }

    @JavascriptInterface
    public boolean isRunning() {
        return LocationAlarmService.isRunning;
    }

    @JavascriptInterface
    public void requestPermissions() {
        List<String> perms = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.ACCESS_FINE_LOCATION);
            perms.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!perms.isEmpty()) {
            ActivityCompat.requestPermissions(
                    activity,
                    perms.toArray(new String[0]),
                    REQ_PERMISSIONS
            );
        }
    }

    @JavascriptInterface
    public void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", activity.getPackageName(), null));
        activity.startActivity(intent);
    }
}
