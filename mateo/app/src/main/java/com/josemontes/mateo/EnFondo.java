package com.josemontes.mateo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * La llamada con Zeus en segundo plano: mientras dura, este servicio (con el micrófono) deja que Zeus siga
 * escuchando y hablando aunque salgás de la app o apagués la pantalla. La notificación muestra en qué está
 * y tiene «Hablar» (despierta a Zeus si está en espera) y «Colgar».
 */
public final class EnFondo extends Service {
    static final String HABLAR = "com.josemontes.mateo.HABLAR", COLGAR = "com.josemontes.mateo.COLGAR";
    private static final int ID = 7301;
    private static final String CANAL = "llamada_fondo";

    interface Oyente { void hablar(); void colgar(); }

    /** La pantalla de Zeus, que lleva la llamada. */
    static volatile Oyente oyente;
    static volatile boolean corriendo;

    /** Empieza (se llama con Zeus a la vista: Android no deja empezar el micrófono desde atrás). */
    static boolean empezar(Context c, String texto) {
        try {
            Intent i = new Intent(c, EnFondo.class).putExtra("texto", texto);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
            return true;
        } catch (RuntimeException e) { return false; }
    }

    /** Cambia lo que dice la notificación (sin volver a empezar el servicio). */
    static void aviso(Context c, String texto) {
        if (!corriendo) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) try { nm.notify(ID, notificacion(c, texto)); } catch (RuntimeException ignored) { }
    }

    static void parar(Context c) {
        corriendo = false;
        try { c.stopService(new Intent(c, EnFondo.class)); } catch (RuntimeException ignored) { }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        String a = i == null ? null : i.getAction();
        if (HABLAR.equals(a)) { Oyente o = oyente; if (o != null) o.hablar(); return START_NOT_STICKY; }
        if (COLGAR.equals(a)) {
            Oyente o = oyente;
            if (o != null) o.colgar(); else { corriendo = false; stopSelf(); }
            return START_NOT_STICKY;
        }
        Notification n = notificacion(this, i == null ? null : i.getStringExtra("texto"));
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(ID, n);
            corriendo = true;
        } catch (RuntimeException e) { // Android no dejó usar el micrófono desde atrás
            corriendo = false;
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        corriendo = false;
        Audio.soltarAudifonos(this);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    private static Notification notificacion(Context c, String texto) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26 && nm != null && nm.getNotificationChannel(CANAL) == null)
            nm.createNotificationChannel(new NotificationChannel(CANAL, "Llamada con Zeus en segundo plano", NotificationManager.IMPORTANCE_LOW));
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent abrir = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), f);
        PendingIntent hablar = PendingIntent.getService(c, 1, new Intent(c, EnFondo.class).setAction(HABLAR), f);
        PendingIntent colgar = PendingIntent.getService(c, 2, new Intent(c, EnFondo.class).setAction(COLGAR), f);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CANAL) : new Notification.Builder(c);
        return b.setSmallIcon(R.drawable.ic_noti)
                .setContentTitle("Llamada con Zeus")
                .setContentText(texto == null || texto.isEmpty() ? "Zeus te escucha aunque salgás de la app." : texto)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(abrir)
                .addAction(new Notification.Action.Builder(null, "Hablar", hablar).build())
                .addAction(new Notification.Action.Builder(null, "Colgar", colgar).build())
                .build();
    }
}
