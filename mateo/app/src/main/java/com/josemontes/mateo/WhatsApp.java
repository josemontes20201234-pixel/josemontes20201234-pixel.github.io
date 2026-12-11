package com.josemontes.mateo;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Los WhatsApp de Meraki (WhatsApp Business), tomados de las notificaciones del teléfono: WhatsApp no deja que otras apps
 * lean los chats. Se guardan solo en este teléfono (un día) y viajan a Zeus únicamente dentro de una pregunta de Jose.
 * Una respuesta se manda por la «respuesta rápida» de la notificación, y solo después del «sí» de Jose.
 */
final class WhatsApp {
    private WhatsApp() {}

    static final String PAQUETE = "com.whatsapp.w4b";
    static final String SIN_ACCESO = "Zeus no tiene acceso a tus notificaciones. Dáselo en Ajustes › WhatsApp.";
    static final String SIN_NOTIFICACION = "sin_notificacion";
    private static final long VIDA = 24 * Logica.HORA, RECIENTES = 12 * Logica.HORA;
    private static final int MAX = 60, PARA_ZEUS = 12;

    // ---------- leer una notificación

    /** La clave de la conversación (igual al leer y al contestar): el atajo de WhatsApp, su etiqueta o el nombre del chat. */
    static String clave(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        String s = n == null ? null : n.getShortcutId();
        if (s != null && !s.isEmpty()) return s;
        if (sbn.getTag() != null && !sbn.getTag().isEmpty()) return sbn.getTag();
        CharSequence t = n == null || n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
        if (t == null && n != null && n.extras != null) t = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        return "chat:" + (t == null ? "" : t.toString().trim());
    }

    /** Los mensajes que le escribieron a Jose en esta notificación (los suyos propios no: no tienen remitente). */
    static List<JSONObject> deNotificacion(StatusBarNotification sbn) {
        List<JSONObject> out = new ArrayList<>();
        if (sbn == null || !PAQUETE.equals(sbn.getPackageName())) return out;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return out;
        if ((n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0) return out;
        Bundle e = n.extras;
        Parcelable[] lista = e.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (lista == null && n.category != null && !Notification.CATEGORY_MESSAGE.equals(n.category)) return out; // llamadas y avisos de WhatsApp
        String clave = clave(sbn);
        boolean grupo = e.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false);
        CharSequence conv = e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
        String chat = texto(conv != null ? conv : e.getCharSequence(Notification.EXTRA_TITLE), 80);
        if (lista != null && lista.length > 0) {
            for (Parcelable p : lista) {
                if (!(p instanceof Bundle)) continue;
                Bundle b = (Bundle) p;
                CharSequence de = null;
                if (Build.VERSION.SDK_INT >= 28) {
                    android.app.Person persona = b.getParcelable("sender_person");
                    if (persona != null) de = persona.getName();
                }
                if (de == null) de = b.getCharSequence("sender");
                if (de == null) continue; // sin remitente: lo escribió Jose
                String t = texto(b.getCharSequence("text"), 1000);
                if (t.isEmpty()) continue;
                String quien = texto(de, 80);
                out.add(mensaje(clave, chat.isEmpty() ? quien : chat, quien, t, b.getLong("time", sbn.getPostTime()), grupo));
            }
        } else {
            String t = texto(e.getCharSequence(Notification.EXTRA_TEXT), 1000);
            if (!t.isEmpty() && !chat.isEmpty()) out.add(mensaje(clave, chat, chat, t, n.when > 0 ? n.when : sbn.getPostTime(), grupo));
        }
        return out;
    }

    private static String texto(CharSequence c, int max) {
        String t = c == null ? "" : c.toString().trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static JSONObject mensaje(String clave, String chat, String de, String texto, long t, boolean grupo) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", Logica.waId(clave, t, texto)).put("clave", clave).put("chat", chat).put("de", de).put("texto", texto).put("t", t).put("grupo", grupo);
        } catch (Exception ignored) {}
        return o;
    }

    // ---------- guardarlos en el teléfono

    private static JSONArray todos(Context c) {
        try { return new JSONArray(Red.prefs(c).getString("wa_mensajes", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    /** Guarda los que no estaban y devuelve solo esos (los nuevos de verdad), sin pasar de un día ni de 60. */
    static synchronized List<JSONObject> guardar(Context c, List<JSONObject> llegaron, long ahora) {
        JSONArray viejos = todos(c), quedan = new JSONArray();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < viejos.length(); i++) {
            JSONObject o = viejos.optJSONObject(i);
            if (o != null && o.optLong("t") > ahora - VIDA && ids.add(o.optString("id"))) quedan.put(o);
        }
        List<JSONObject> nuevos = new ArrayList<>();
        for (JSONObject m : llegaron) {
            if (m.optLong("t") <= ahora - VIDA || !ids.add(m.optString("id"))) continue;
            quedan.put(m);
            nuevos.add(m);
        }
        while (quedan.length() > MAX) quedan.remove(0);
        if (!nuevos.isEmpty() || quedan.length() != viejos.length()) Red.prefs(c).edit().putString("wa_mensajes", quedan.toString()).apply();
        return nuevos;
    }

    /** Lo que Zeus ve con cada pregunta: si tiene acceso y los mensajes de las últimas 12 horas (máximo 12). */
    static JSONObject paraZeus(Context c, long ahora) {
        JSONObject wa = new JSONObject();
        try {
            boolean activo = tieneAcceso(c);
            wa.put("activo", activo).put("mensajes", activo ? recientes(c, ahora) : new JSONArray());
        } catch (Exception ignored) {}
        return wa;
    }

    /** Los mensajes de las últimas 12 horas, del más viejo al más nuevo (máximo 12), sin la marca interna. */
    static JSONArray recientes(Context c, long ahora) {
        List<JSONObject> l = new ArrayList<>();
        JSONArray a = todos(c), lista = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optLong("t") > ahora - RECIENTES) l.add(o);
        }
        l.sort((x, y) -> Long.compare(x.optLong("t"), y.optLong("t")));
        for (JSONObject o : l.subList(Math.max(0, l.size() - PARA_ZEUS), l.size())) {
            try {
                lista.put(new JSONObject().put("clave", o.optString("clave")).put("chat", o.optString("chat")).put("de", o.optString("de"))
                        .put("texto", o.optString("texto")).put("t", o.optLong("t")).put("grupo", o.optBoolean("grupo")));
            } catch (Exception ignored) {}
        }
        return lista;
    }

    // ---------- acceso a las notificaciones

    static boolean tieneAcceso(Context c) {
        ComponentName yo = new ComponentName(c, Notis.class);
        if (Build.VERSION.SDK_INT >= 27) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            return nm != null && nm.isNotificationListenerAccessGranted(yo);
        }
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(yo.flattenToString());
    }

    /** La pantalla de Android donde Jose le da a Zeus el acceso a las notificaciones (directo a Zeus si el teléfono lo permite). */
    static Intent ajustesDeAcceso(Context c, boolean directo) {
        if (directo && Build.VERSION.SDK_INT >= 30)
            return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(c, Notis.class).flattenToString());
        return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
    }

    // ---------- contestar (solo después del «sí» de Jose)

    /** Manda la respuesta por la «respuesta rápida» de la notificación de ese chat. null = se mandó; si no, por qué no. */
    static String contestar(Context c, String clave, String texto) {
        Notis s = Notis.activo;
        if (s == null) return SIN_ACCESO;
        StatusBarNotification[] activas;
        try { activas = s.getActiveNotifications(); } catch (RuntimeException e) { activas = null; }
        if (activas != null) for (StatusBarNotification sbn : activas) {
            if (!PAQUETE.equals(sbn.getPackageName())) continue;
            Notification n = sbn.getNotification();
            if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0 || !clave.equals(clave(sbn))) continue;
            Notification.Action a = accionResponder(n);
            if (a == null) continue;
            try {
                RemoteInput[] ri = a.getRemoteInputs();
                Bundle res = new Bundle();
                for (RemoteInput r : ri) res.putCharSequence(r.getResultKey(), texto);
                Intent i = new Intent();
                RemoteInput.addResultsToIntent(ri, i, res);
                if (Build.VERSION.SDK_INT >= 28) RemoteInput.setResultsSource(i, RemoteInput.SOURCE_FREE_FORM_INPUT);
                a.actionIntent.send(c, 0, i);
                return null;
            } catch (PendingIntent.CanceledException | RuntimeException e) {
                return "WhatsApp no aceptó la respuesta. Abrí el chat y mandala vos.";
            }
        }
        return SIN_NOTIFICACION;
    }

    /** La acción de responder de la notificación (la que tiene un cuadro para escribir); prefiere la marcada como «responder». */
    static Notification.Action accionResponder(Notification n) {
        if (n.actions == null) return null;
        Notification.Action primera = null;
        for (Notification.Action a : n.actions) {
            RemoteInput[] ri = a.getRemoteInputs();
            if (ri == null || ri.length == 0 || a.actionIntent == null) continue;
            if (Build.VERSION.SDK_INT >= 28 && a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY) return a;
            if (primera == null) primera = a;
        }
        return primera;
    }

    /**
     * Respaldo si la notificación ya no está (Jose ya abrió el chat): abre el chat con el mensaje escrito para que él toque
     * enviar. Si no se sabe el número (un grupo), copia el mensaje y abre WhatsApp Business. Devuelve qué decirle a Jose.
     */
    static String abrirParaMandar(Context c, String clave, String chat, String texto) {
        String enlace = Logica.waLinkChat(clave, texto);
        try {
            if (enlace != null) {
                c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(enlace)).setPackage(PAQUETE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return "Ese chat ya no tiene la respuesta rápida, así que te abrí WhatsApp con el mensaje escrito: solo dale enviar.";
            }
            ClipboardManager cm = c.getSystemService(ClipboardManager.class);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Zeus", texto));
            Intent i = c.getPackageManager().getLaunchIntentForPackage(PAQUETE);
            if (i != null) c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return "Ese chat ya no tiene la respuesta rápida. Copié el mensaje: abrí el chat de " + chat + " y pegalo.";
        } catch (RuntimeException e) {
            return "No pude abrir WhatsApp. El mensaje era: " + texto;
        }
    }
}
