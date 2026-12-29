package com.tanatos.naodurmanoponto;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

public class LocationAlarmService extends Service implements LocationListener {
    public static final String ACTION_START = "com.tanatos.naodurmanoponto.ACTION_START";
    public static final String ACTION_STOP = "com.tanatos.naodurmanoponto.ACTION_STOP";

    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LNG = "extra_lng";
    public static final String EXTRA_RADIUS = "extra_radius";
    public static final String EXTRA_NAME = "extra_name";

    private static final String CHANNEL_TRACKING = "gps_alarm_tracking";
    private static final String CHANNEL_RINGING = "gps_alarm_ringing";
    private static final int NOTIFICATION_ID = 1001;

    public static volatile boolean isRunning = false;
    public static volatile boolean isRinging = false;

    private LocationManager locationManager;
    private PowerManager.WakeLock wakeLock;
    private MediaPlayer mediaPlayer;
    private Vibrator vibrator;

    private double targetLat = 0;
    private double targetLng = 0;
    private double radiusMeters = 500;
    private String targetName = "Destino";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannels();
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopAlarmAndService();
            return START_NOT_STICKY;
        }

        if (intent != null) {
            targetLat = intent.getDoubleExtra(EXTRA_LAT, 0);
            targetLng = intent.getDoubleExtra(EXTRA_LNG, 0);
            radiusMeters = intent.getDoubleExtra(EXTRA_RADIUS, 500);
            String name = intent.getStringExtra(EXTRA_NAME);
            targetName = (name != null && !name.trim().isEmpty()) ? name.trim() : "Destino";
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return START_NOT_STICKY;
        }

        isRunning = true;
        isRinging = false;
        stopRingingMedia();

        Notification notif = buildNotification(
                "Monitorando: " + targetName,
                "Aguardando sinal de GPS... (raio " + Math.round(radiusMeters) + " m)",
                false
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, notif);
        }

        acquireWakeLock();
        startLocationUpdates();
        return START_STICKY;
    }

    private void startLocationUpdates() {
        if (locationManager == null) return;
        try {
            locationManager.removeUpdates(this);
        } catch (Exception ignored) {}

        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 2000L, 5f, this, Looper.getMainLooper());
            }
        } catch (SecurityException ignored) {}

        try {
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 4000L, 10f, this, Looper.getMainLooper());
            }
        } catch (SecurityException ignored) {}
    }

    @Override
    public void onLocationChanged(Location location) {
        if (location == null || !isRunning) return;
        float[] results = new float[1];
        Location.distanceBetween(
                location.getLatitude(), location.getLongitude(),
                targetLat, targetLng, results
        );
        float distance = results[0];

        if (!isRinging) {
            String distText = formatDist(distance);
            updateNotification(
                    "Monitorando: " + targetName,
                    "Distância: " + distText + " • Raio: " + Math.round(radiusMeters) + " m",
                    false
            );
            if (distance <= radiusMeters) {
                triggerAlarm(distText);
            }
        }
    }

    private void triggerAlarm(String distText) {
        isRinging = true;
        updateNotification(
                "CHEGANDO AO PONTO!",
                targetName + " • Distância atual: " + distText,
                true
        );

        try {
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) {
                alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            }
            if (alarmUri == null) {
                alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }

            if (mediaPlayer == null) {
                mediaPlayer = new MediaPlayer();
            } else {
                mediaPlayer.reset();
            }
            mediaPlayer.setAudioAttributes(
                    new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
            );
            mediaPlayer.setDataSource(this, alarmUri);
            mediaPlayer.setLooping(true);
            mediaPlayer.prepare();
            mediaPlayer.start();
        } catch (Exception ignored) {}

        try {
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = new long[]{0, 600, 300, 600, 300};
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                } else {
                    vibrator.vibrate(pattern, 0);
                }
            }
        } catch (Exception ignored) {}
    }

    private void stopRingingMedia() {
        try {
            if (mediaPlayer != null) {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
                mediaPlayer = null;
            }
        } catch (Exception ignored) {}

        try {
            if (vibrator != null) {
                vibrator.cancel();
            }
        } catch (Exception ignored) {}
    }

    private void stopAlarmAndService() {
        isRunning = false;
        isRinging = false;
        stopRingingMedia();
        try {
            if (locationManager != null) locationManager.removeUpdates(this);
        } catch (Exception ignored) {}
        releaseWakeLock();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        stopSelf();
    }

    private void acquireWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) return;
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NaoDurmaNoPonto::GpsLock");
            wakeLock.acquire(4 * 60 * 60 * 1000L); // máx. 4 horas
        }
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
            wakeLock = null;
        } catch (Exception ignored) {}
    }

    private void updateNotification(String title, String text, boolean highPriority) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIFICATION_ID, buildNotification(title, text, highPriority));
        }
    }

    private Notification buildNotification(String title, String text, boolean highPriority) {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, LocationAlarmService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
                this, 1, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String channelId = highPriority ? CHANNEL_RINGING : CHANNEL_TRACKING;
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(openPi)
                .setOngoing(true)
                .setOnlyAlertOnce(!highPriority)
                .setCategory(highPriority ? NotificationCompat.CATEGORY_ALARM : NotificationCompat.CATEGORY_SERVICE)
                .setPriority(highPriority ? NotificationCompat.PRIORITY_MAX : NotificationCompat.PRIORITY_LOW)
                .addAction(0, highPriority ? "Parar alarme" : "Parar", stopPi);

        if (highPriority) {
            builder.setFullScreenIntent(openPi, true);
        }
        return builder.build();
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel tracking = new NotificationChannel(
                CHANNEL_TRACKING,
                "Monitoramento GPS",
                NotificationManager.IMPORTANCE_LOW
        );
        tracking.setDescription("Notificação exibida enquanto o despertador GPS está ativo.");
        tracking.setSound(null, null);
        nm.createNotificationChannel(tracking);

        NotificationChannel ringing = new NotificationChannel(
                CHANNEL_RINGING,
                "Alarme de Chegada",
                NotificationManager.IMPORTANCE_HIGH
        );
        ringing.setDescription("Alerta disparado ao entrar no raio do destino.");
        ringing.enableVibration(true);
        nm.createNotificationChannel(ringing);
    }

    private String formatDist(float meters) {
        if (meters >= 1000f) {
            return String.format(java.util.Locale.US, "%.2f km", meters / 1000f);
        }
        return Math.round(meters) + " m";
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        isRinging = false;
        stopRingingMedia();
        try {
            if (locationManager != null) locationManager.removeUpdates(this);
        } catch (Exception ignored) {}
        releaseWakeLock();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {}

    @Override
    public void onProviderDisabled(String provider) {}
}
