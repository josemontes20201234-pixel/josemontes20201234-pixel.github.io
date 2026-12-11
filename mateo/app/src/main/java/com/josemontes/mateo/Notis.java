package com.josemontes.mateo;

import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONObject;

import java.util.List;

/**
 * El acceso a las notificaciones que Jose le da a Zeus en Ajustes › WhatsApp. Solo mira las de WhatsApp Business
 * (com.whatsapp.w4b): las demás apps ni se leen. Guarda los mensajes nuevos en el teléfono y, si Zeus está a la vista,
 * le avisa para leerlos en voz alta.
 */
public class Notis extends NotificationListenerService {
    /** Avisa a la pantalla de Zeus (solo mientras está a la vista) que llegaron mensajes nuevos. */
    interface Oyente { void llegaron(List<JSONObject> nuevos); }

    static volatile Notis activo;
    static volatile Oyente oyente;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    public void onListenerConnected() {
        activo = this;
        // lo que ya estaba en la barra al conectar se guarda, pero no se lee en voz alta
        try {
            StatusBarNotification[] a = getActiveNotifications();
            long ahora = System.currentTimeMillis();
            if (a != null) for (StatusBarNotification sbn : a) WhatsApp.guardar(this, WhatsApp.deNotificacion(sbn), ahora);
        } catch (RuntimeException ignored) {}
    }

    @Override
    public void onListenerDisconnected() {
        if (activo == this) activo = null;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !WhatsApp.PAQUETE.equals(sbn.getPackageName())) return;
        List<JSONObject> nuevos;
        try { nuevos = WhatsApp.guardar(this, WhatsApp.deNotificacion(sbn), System.currentTimeMillis()); }
        catch (RuntimeException e) { return; }
        Oyente o = oyente;
        if (o != null && !nuevos.isEmpty()) h.post(() -> o.llegaron(nuevos));
    }
}
