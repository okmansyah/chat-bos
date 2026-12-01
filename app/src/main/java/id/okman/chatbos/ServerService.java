package id.okman.chatbos;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.net.wifi.WifiManager;

/** Menjaga server tetap hidup walau aplikasi di latar belakang (notifikasi tetap). */
public class ServerService extends Service {
    private static final String KANAL = "chatbos";
    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(KANAL, "Server Chat Bos",
                    NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        int piFlag = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent buka = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), piFlag);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, KANAL) : new Notification.Builder(this);
        Notification n = b.setContentTitle("Server Chat Bos aktif")
                .setContentText("IP " + MainActivity.ipHp() + " port " + Server.PORT)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentIntent(buka)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }

        if (wakeLock == null) {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "chatbos:server");
            wakeLock.acquire();
        }
        if (wifiLock == null) {        // cegah WiFi HP tidur saat layar mati
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            int mode = Build.VERSION.SDK_INT >= 29 ? 4 /* FULL_LOW_LATENCY */ : 3 /* FULL_HIGH_PERF */;
            wifiLock = wm.createWifiLock(mode, "chatbos:wifi");
            wifiLock.acquire();
        }
        Server.get().mulai();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        Server.get().berhenti();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
