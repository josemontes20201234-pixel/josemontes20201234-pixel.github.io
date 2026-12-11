package com.josemontes.mateo;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Las alarmas de Zeus: el resumen de la mañana, el aviso 30 minutos antes de cada cita, el cierre del día
 * y la revisión cada media hora.
 */
final class Alarmas {
    static final String MANANA = "com.josemontes.mateo.ZEUS_MANANA", CITA = "com.josemontes.mateo.ZEUS_CITA", CIERRE = "com.josemontes.mateo.ZEUS_CIERRE",
            RECORDATORIO = "com.josemontes.mateo.ZEUS_RECORDATORIO";
    static final int JOB_REVISOR = 77, JOB_MANANA = 78, JOB_CIERRE = 79, JOB_CORREOS = 80;

    private Alarmas() {}

    static void programarTodo(Context c) {
        programarManana(c);
        programarCierre(c);
        programarRevisor(c);
        programarCorreos(c);
        programarRecordatorios(c);
    }

    private static int codigoRecordatorio(int id) { return 500000 + Math.floorMod(id, 400000); }

    /** Un recordatorio por voz: suena a su hora con el texto. */
    static void programarRecordatorio(Context c, int id, long t, String texto) {
        Intent i = new Intent(c, Receptor.class).setAction(RECORDATORIO).putExtra("id", id).putExtra("texto", texto);
        poner(c, t, PendingIntent.getBroadcast(c, codigoRecordatorio(id), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    static void quitarRecordatorio(Context c, int id) {
        PendingIntent pi = PendingIntent.getBroadcast(c, codigoRecordatorio(id), new Intent(c, Receptor.class).setAction(RECORDATORIO),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
        if (pi == null) return;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(pi);
        pi.cancel();
    }

    /** Vuelve a poner todos los recordatorios que faltan (al abrir, al encender el teléfono y al actualizar la app). */
    static void programarRecordatorios(Context c) {
        for (JSONObject o : Recordatorios.pendientes(c)) programarRecordatorio(c, o.optInt("id"), o.optLong("t"), o.optString("texto"));
    }

    static int horaManana(Context c) { return Red.prefs(c).getInt("hora_manana", 5); }
    static int minManana(Context c) { return Red.prefs(c).getInt("min_manana", 30); }
    static int horaCierre(Context c) { return Red.prefs(c).getInt("hora_cierre", 17); }
    static int minCierre(Context c) { return Red.prefs(c).getInt("min_cierre", 0); }

    static void programarManana(Context c) {
        long t = Logica.proximaManana(System.currentTimeMillis(), horaManana(c), minManana(c), true);
        Intent i = new Intent(c, Receptor.class).setAction(MANANA);
        poner(c, t, PendingIntent.getBroadcast(c, 100, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    /** El cierre del día: de martes a domingo, a la hora del cierre (por defecto 5:00 p. m.). */
    static void programarCierre(Context c) {
        long t = Logica.proximoCierre(System.currentTimeMillis(), horaCierre(c), minCierre(c));
        Intent i = new Intent(c, Receptor.class).setAction(CIERRE);
        poner(c, t, PendingIntent.getBroadcast(c, 102, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    /** Trae los números del día para el cierre, apenas haya internet (la Caja se lee gratis, sin Claude). */
    static void pedirCierreLuego(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        try {
            js.schedule(new JobInfo.Builder(JOB_CIERRE, new ComponentName(c, Revisor.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build());
        } catch (RuntimeException e) { Log.w("Zeus", "No se pudo pedir el cierre", e); }
    }

    private static void poner(Context c, long t, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        } catch (RuntimeException e) { Log.w("Zeus", "No se pudo poner la alarma", e); }
    }

    static int codigoCita(long t) { return 1000 + (int) ((t / 60000L) % 1000000L); }

    /** Pone el aviso de cada cita que todavía no pasó y quita los de citas que ya no están (canceladas o movidas). */
    static void programarCitas(Context c, JSONArray citas) {
        if (citas == null) return;
        SharedPreferences p = Red.prefs(c);
        Set<String> antes = new HashSet<>(p.getStringSet("citas_programadas", new HashSet<>()));
        List<Long> tiempos = new ArrayList<>();
        Map<Long, JSONObject> porTiempo = new HashMap<>();
        for (int i = 0; i < citas.length(); i++) {
            JSONObject o = citas.optJSONObject(i);
            if (o == null || o.optLong("t", 0) <= 0) continue;
            tiempos.add(o.optLong("t"));
            porTiempo.put(o.optLong("t"), o);
        }
        Set<String> ahora = new HashSet<>();
        for (long t : Logica.citasAProgramar(tiempos, System.currentTimeMillis())) {
            JSONObject o = porTiempo.get(t);
            Intent i = new Intent(c, Receptor.class).setAction(CITA)
                    .putExtra("t", t).putExtra("nombre", o.optString("nombre")).putExtra("servicio", o.optString("servicio")).putExtra("tel", o.optString("tel"));
            poner(c, t - Logica.AVISO_CITA, PendingIntent.getBroadcast(c, codigoCita(t), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            ahora.add(String.valueOf(t));
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (String s : antes) {
            if (ahora.contains(s)) continue;
            long t;
            try { t = Long.parseLong(s); } catch (NumberFormatException e) { continue; }
            PendingIntent pi = PendingIntent.getBroadcast(c, codigoCita(t), new Intent(c, Receptor.class).setAction(CITA), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
            if (pi != null) { if (am != null) am.cancel(pi); pi.cancel(); }
        }
        p.edit().putStringSet("citas_programadas", ahora).apply();
    }

    /** Cada media hora, con internet: trae la agenda, pone los avisos de citas y revisa presupuesto e inventario. */
    static void programarRevisor(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null || js.getPendingJob(JOB_REVISOR) != null) return;
        try {
            js.schedule(new JobInfo.Builder(JOB_REVISOR, new ComponentName(c, Revisor.class))
                    .setPeriodic(30 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build());
        } catch (RuntimeException e) { Log.w("Zeus", "No se pudo programar la revisión", e); }
    }

    /** Cada 15 minutos (lo mínimo de Android), con internet: lo que hizo el agente de correos, para avisarlo. */
    static void programarCorreos(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null || js.getPendingJob(JOB_CORREOS) != null) return;
        try {
            js.schedule(new JobInfo.Builder(JOB_CORREOS, new ComponentName(c, Revisor.class))
                    .setPeriodic(15 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build());
        } catch (RuntimeException e) { Log.w("Zeus", "No se pudo programar la revisión de correos", e); }
    }

    /** Trae el texto del resumen en segundo plano, apenas el teléfono lo permita y haya internet. */
    static void pedirResumenLuego(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        try {
            js.schedule(new JobInfo.Builder(JOB_MANANA, new ComponentName(c, Revisor.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build());
        } catch (RuntimeException e) { Log.w("Zeus", "No se pudo pedir el resumen", e); }
    }
}
