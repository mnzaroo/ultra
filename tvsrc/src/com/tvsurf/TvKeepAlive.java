package com.tvsurf;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;

/** Called from UltraVpnService so the VPN runs as a foreground service and is not killed in the background. */
public final class TvKeepAlive {
    private static final String CHANNEL = "tv_vpn_keepalive";
    private static final int ID = 4711;
    private static PowerManager.WakeLock lock;

    private TvKeepAlive() {}

    public static void promote(Service s) {
        try {
            Context c = s.getApplicationContext();
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(CHANNEL, "VPN connection", NotificationManager.IMPORTANCE_LOW));
                b = new Notification.Builder(c, CHANNEL);
            } else {
                b = new Notification.Builder(c);
            }
            Intent open = new Intent(c, TvActivity.class);
            int flags = Build.VERSION.SDK_INT >= 23 ? (PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : PendingIntent.FLAG_UPDATE_CURRENT;
            b.setContentTitle("Ultrasurf VPN TV")
             .setContentText("VPN is running")
             .setSmallIcon(c.getApplicationInfo().icon)
             .setOngoing(true)
             .setContentIntent(PendingIntent.getActivity(c, 0, open, flags));
            s.startForeground(ID, b.build());
        } catch (Throwable ignored) {
        }
        try {
            if (lock == null) {
                PowerManager pm = (PowerManager) s.getSystemService(Context.POWER_SERVICE);
                lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tvsurf:vpn");
                lock.setReferenceCounted(false);
            }
            if (!lock.isHeld()) lock.acquire();
        } catch (Throwable ignored) {
        }
    }

    public static void release(Service s) {
        try { if (lock != null && lock.isHeld()) lock.release(); } catch (Throwable ignored) {}
        try { s.stopForeground(true); } catch (Throwable ignored) {}
    }
}
