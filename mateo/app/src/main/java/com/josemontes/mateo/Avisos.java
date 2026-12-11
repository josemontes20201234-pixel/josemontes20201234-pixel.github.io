package com.josemontes.mateo;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;

/** Las notificaciones de Zeus. Ninguna manda nada a nadie: los mensajes a clientes abren WhatsApp y Jose toca enviar. */
final class Avisos {
    static final String MANANA = "zeus_manana", CITAS = "zeus_citas", PRESUPUESTO = "zeus_presupuesto", SALDO = "zeus_saldo", INVENTARIO = "zeus_inventario",
            CIERRE = "zeus_cierre", RECORDATORIOS = "zeus_recordatorios", CORREOS = "zeus_correos";
    static final int ID_MANANA = 101, ID_CIERRE = 102, ID_PRESUPUESTO = 103, ID_SALDO = 104, ID_INVENTARIO = 105;

    private Avisos() {}

    static void canales(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        crear(nm, MANANA, "Resumen de la mañana", NotificationManager.IMPORTANCE_HIGH);
        crear(nm, CITAS, "Citas (30 minutos antes)", NotificationManager.IMPORTANCE_HIGH);
        crear(nm, PRESUPUESTO, "Presupuesto de Zeus", NotificationManager.IMPORTANCE_DEFAULT);
        crear(nm, SALDO, "Saldo de Anthropic", NotificationManager.IMPORTANCE_HIGH);
        crear(nm, INVENTARIO, "Inventario que se acaba", NotificationManager.IMPORTANCE_DEFAULT);
        crear(nm, CIERRE, "Cierre del día", NotificationManager.IMPORTANCE_HIGH);
        crear(nm, RECORDATORIOS, "Recordatorios", NotificationManager.IMPORTANCE_HIGH);
        crear(nm, CORREOS, "Correos (lo que hizo el agente)", NotificationManager.IMPORTANCE_DEFAULT);
    }

    private static void crear(NotificationManager nm, String id, String nombre, int importancia) {
        if (nm.getNotificationChannel(id) == null) nm.createNotificationChannel(new NotificationChannel(id, nombre, importancia));
    }

    private static boolean permitido(Context c) {
        return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private static void mostrar(Context c, int id, Notification.Builder b) {
        if (!permitido(c)) return;
        canales(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(id, b.build());
    }

    private static Notification.Builder base(Context c, String canal, String titulo, String texto) {
        return new Notification.Builder(c, canal)
                .setSmallIcon(R.drawable.ic_noti)
                .setColor(Paleta.porId(Red.prefs(c).getString("paleta", "lima")).acento)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setStyle(new Notification.BigTextStyle().bigText(texto))
                .setAutoCancel(true);
    }

    private static Notification.Action accion(Context c, String titulo, PendingIntent pi) {
        return new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_noti), titulo, pi).build();
    }

    static PendingIntent abrirZeus(Context c, int req, String leer) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (leer != null) i.putExtra("leer", leer);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static PendingIntent abrirEnlace(Context c, int req, String url) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** El resumen de la mañana (o de la semana). Con texto null queda el aviso corto y el texto se pide al tocar «Escuchar». */
    static void manana(Context c, String texto, boolean semana) {
        PendingIntent escuchar = abrirZeus(c, 201, "manana");
        String t = texto != null ? texto : semana ? "Tocá «Escuchar» y te leo cómo te fue la semana pasada." : "Tocá «Escuchar» y te leo cómo viene el día.";
        mostrar(c, ID_MANANA, base(c, MANANA, semana ? "Tu semana, Jose" : "Buenos días, Jose", t)
                .setContentIntent(escuchar)
                .addAction(accion(c, "▶ Escuchar", escuchar)));
    }

    /** El cierre del día: lo vendido, lo gastado y cómo va la meta. «Escuchar» abre Zeus y lo lee en voz alta. */
    static void cierre(Context c, String texto) {
        PendingIntent escuchar = abrirZeus(c, 202, "cierre");
        mostrar(c, ID_CIERRE, base(c, CIERRE, "Cierre del día", texto)
                .setContentIntent(escuchar)
                .addAction(accion(c, "▶ Escuchar", escuchar)));
    }

    /** Un recordatorio por voz que llegó a su hora. */
    static void recordatorio(Context c, int id, String texto) {
        String t = texto == null || texto.trim().isEmpty() ? "Tenés un recordatorio." : texto.trim();
        int n = Math.floorMod(id, 100000);
        mostrar(c, 600000 + n, base(c, RECORDATORIOS, "⏰ Recordatorio", t).setContentIntent(abrirZeus(c, 700000 + n, null)));
    }

    static void cita(Context c, long t, String nombre, String servicio, String tel) {
        String quien = nombre == null || nombre.trim().isEmpty() ? "un cliente" : nombre.trim();
        String hora = Logica.horaSV(t);
        String detalle = (servicio == null || servicio.isEmpty() ? "" : servicio + " · ") + "a las " + hora;
        int id = 300000 + (int) ((t / 60000L) % 100000L);
        Notification.Builder b = base(c, CITAS, "En 30 min: " + quien, detalle).setContentIntent(abrirZeus(c, id, null));
        String wa = Logica.waLink(tel, Logica.msgRecordatorio(nombre, hora));
        if (wa != null) b.addAction(accion(c, "Mandarle recordatorio", abrirEnlace(c, id + 1, wa)));
        mostrar(c, id, b);
    }

    static void presupuesto(Context c, int porcentaje, double gastado, double limite) {
        String titulo = porcentaje >= 100 ? "Zeus llegó a su tope del mes" : "Zeus ya usó el " + porcentaje + " % del mes";
        String t = porcentaje >= 100
                ? "Se usaron los " + Red.dinero(limite) + " de este mes. Zeus no puede responder hasta el próximo mes; si querés, subí el tope en Ajustes › Tope del mes."
                : "Lleva " + Red.dinero(gastado) + " de " + Red.dinero(limite) + ". Te quedan " + Red.dinero(Math.max(0, limite - gastado)) + " para este mes.";
        mostrar(c, ID_PRESUPUESTO, base(c, PRESUPUESTO, titulo, t).setContentIntent(abrirZeus(c, 203, null)));
    }

    static void sinSaldo(Context c) {
        mostrar(c, ID_SALDO, base(c, SALDO, "Se acabó el saldo de Anthropic",
                "Ni Leo ni Zeus pueden responder hasta que recargués. Tocá aquí para ir a la consola de Anthropic.")
                .setContentIntent(abrirEnlace(c, 204, "https://console.anthropic.com/settings/billing")));
    }

    /** Lo que hizo el agente de correos: lo que contestó solo y lo que le dejó a Jose. Cada tanda es su propio aviso. */
    static void correos(Context c, String titulo, String texto) {
        int id = 800000 + (int) ((System.currentTimeMillis() / 1000L) % 100000L);
        mostrar(c, id, base(c, CORREOS, titulo, texto).setContentIntent(abrirZeus(c, id, null)));
    }

    static void inventario(Context c, String productos) {
        mostrar(c, ID_INVENTARIO, base(c, INVENTARIO, "Se está acabando", productos + ". Revisá el inventario en el CRM.")
                .setContentIntent(abrirZeus(c, 205, null)));
    }
}
