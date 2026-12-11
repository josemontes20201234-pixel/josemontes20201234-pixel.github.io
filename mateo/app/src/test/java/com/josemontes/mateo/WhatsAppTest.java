package com.josemontes.mateo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/** Cómo Zeus lee las notificaciones de WhatsApp Business. Solo datos inventados. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class WhatsAppTest {
    private static final String CARLOS = "50370000001@s.whatsapp.net";
    private Context c;
    private long ahora;

    @Before
    public void antes() {
        c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("mateo", 0).edit().clear().commit();
        ahora = System.currentTimeMillis();
        Notis.activo = null;
    }

    private Notification.Action responder() {
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent("prueba.RESPONDER"), PendingIntent.FLAG_MUTABLE);
        return new Notification.Action.Builder(null, "Responder", pi).addRemoteInput(new RemoteInput.Builder("respuesta").setLabel("Responder").build())
                .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY).build();
    }

    private StatusBarNotification sbn(String paquete, Notification n, String tag) {
        return new StatusBarNotification(paquete, paquete, 1, tag, 10123, 0, 0, n, Process.myUserHandle(), ahora);
    }

    /** Un chat con Carlos: dos mensajes de él y uno que mandó Jose (sin remitente). */
    private Notification chatConCarlos() {
        Person carlos = new Person.Builder().setName("Carlos (prueba)").setKey(CARLOS).build();
        Person yo = new Person.Builder().setName("Tú").build();
        Notification.MessagingStyle st = new Notification.MessagingStyle(yo)
                .addMessage(new Notification.MessagingStyle.Message("Hola", ahora - 120_000, carlos))
                .addMessage(new Notification.MessagingStyle.Message("¿Hay espacio a las 3?", ahora - 60_000, carlos))
                .addMessage(new Notification.MessagingStyle.Message("Ya te digo", ahora - 30_000, (Person) null));
        return new Notification.Builder(c, "prueba").setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(st)
                .setCategory(Notification.CATEGORY_MESSAGE).setShortcutId(CARLOS).addAction(responder()).build();
    }

    @Test
    public void leeLosMensajesDeUnChatSinLosDeJose() {
        List<JSONObject> m = WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, chatConCarlos(), CARLOS));
        assertEquals(2, m.size());
        assertEquals("Hola", m.get(0).optString("texto"));
        assertEquals("¿Hay espacio a las 3?", m.get(1).optString("texto"));
        assertEquals(CARLOS, m.get(1).optString("clave"));
        assertEquals("Carlos (prueba)", m.get(1).optString("chat"));
        assertEquals("Carlos (prueba)", m.get(1).optString("de"));
        assertFalse(m.get(1).optBoolean("grupo"));
        assertEquals(ahora - 60_000, m.get(1).optLong("t"));
    }

    @Test
    public void enUnGrupoDiceQuienEscribio() {
        Person ana = new Person.Builder().setName("Ana (prueba)").build();
        Notification.MessagingStyle st = new Notification.MessagingStyle(new Person.Builder().setName("Tú").build())
                .setConversationTitle("Familia (prueba)").setGroupConversation(true)
                .addMessage(new Notification.MessagingStyle.Message("¿Vienen el domingo?", ahora - 5_000, ana));
        Notification n = new Notification.Builder(c, "prueba").setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(st)
                .setCategory(Notification.CATEGORY_MESSAGE).setShortcutId("120363000000000000@g.us").build();
        List<JSONObject> m = WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, n, null));
        assertEquals(1, m.size());
        assertEquals("Familia (prueba)", m.get(0).optString("chat"));
        assertEquals("Ana (prueba)", m.get(0).optString("de"));
        assertTrue(m.get(0).optBoolean("grupo"));
    }

    @Test
    public void otrasAppsYResumenesNoSeLeen() {
        assertTrue(WhatsApp.deNotificacion(sbn("com.whatsapp", chatConCarlos(), CARLOS)).isEmpty()); // solo WhatsApp Business
        Notification resumen = new Notification.Builder(c, "prueba").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("WhatsApp Business").setContentText("3 mensajes nuevos").setGroup("g").setGroupSummary(true).build();
        assertTrue(WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, resumen, null)).isEmpty());
        Notification llamada = new Notification.Builder(c, "prueba").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Carlos (prueba)").setContentText("Llamada entrante").setCategory(Notification.CATEGORY_CALL).build();
        assertTrue(WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, llamada, CARLOS)).isEmpty());
    }

    @Test
    public void noGuardaNiAvisaDosVecesElMismoMensaje() {
        List<JSONObject> m = WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, chatConCarlos(), CARLOS));
        assertEquals(2, WhatsApp.guardar(c, m, ahora).size());
        assertEquals(0, WhatsApp.guardar(c, WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, chatConCarlos(), CARLOS)), ahora).size()); // WhatsApp repite la conversación
        JSONArray r = WhatsApp.recientes(c, ahora);
        assertEquals(2, r.length());
        assertEquals("¿Hay espacio a las 3?", r.optJSONObject(1).optString("texto"));
        assertFalse(r.optJSONObject(1).has("id"));
        assertEquals(0, WhatsApp.recientes(c, ahora + 13 * Logica.HORA).length()); // a Zeus solo le llegan los de 12 horas
    }

    @Test
    public void sinAccesoZeusLoSabeYNoMandaNada() throws Exception {
        WhatsApp.guardar(c, WhatsApp.deNotificacion(sbn(WhatsApp.PAQUETE, chatConCarlos(), CARLOS)), ahora);
        JSONObject wa = WhatsApp.paraZeus(c, ahora);
        assertFalse(wa.getBoolean("activo"));
        assertEquals(0, wa.getJSONArray("mensajes").length());
        assertEquals(WhatsApp.SIN_ACCESO, WhatsApp.contestar(c, CARLOS, "Sí, vení a las 3"));
    }

    @Test
    public void encuentraLaRespuestaRapida() {
        Notification.Action a = WhatsApp.accionResponder(chatConCarlos());
        assertNotNull(a);
        assertEquals("respuesta", a.getRemoteInputs()[0].getResultKey());
        Notification sinRespuesta = new Notification.Builder(c, "prueba").setSmallIcon(android.R.drawable.ic_dialog_info).setContentText("hola").build();
        assertNull(WhatsApp.accionResponder(sinRespuesta));
    }
}
