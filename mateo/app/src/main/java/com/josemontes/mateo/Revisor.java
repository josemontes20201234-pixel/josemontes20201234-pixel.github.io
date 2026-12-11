package com.josemontes.mateo;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/** Trabajo en segundo plano: la revisión de cada media hora y el texto del resumen de la mañana. */
public class Revisor extends JobService {
    @Override
    public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            boolean otraVez = false;
            try {
                if (p.getJobId() == Alarmas.JOB_MANANA) {
                    // sin respuesta del servidor (sin internet) se reintenta; si el servidor contestó, ya no
                    if (Zeus.resumenDeHoy(this) == null) otraVez = !Zeus.pedirResumen(this, true).has("texto");
                } else if (p.getJobId() == Alarmas.JOB_CIERRE) otraVez = cierre(this);
                else revisar(this);
            } catch (Exception ignored) {
            } finally {
                jobFinished(p, otraVez);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters p) { return true; }

    /**
     * El cierre del día: trae lo vendido y gastado hoy y en el mes, y deja el aviso para escucharlo.
     * Devuelve true si hay que reintentar (no hubo internet). Si ya es otro día, no avisa (serían números viejos).
     */
    static boolean cierre(Context c) {
        SharedPreferences p = Red.prefs(c);
        String dia = Zeus.diaSV();
        if (!dia.equals(p.getString("cierre_para", ""))) return false;
        JSONObject r = Zeus.agenda(c);
        JSONObject h = r.optJSONObject("hoy");
        if (h == null) return r.optString("error", "").contains("Sin conexión");
        JSONObject mes = r.optJSONObject("mes");
        double meta = p.getFloat("meta", (float) Logica.META_POR_DEFECTO);
        double llevado = mes == null ? 0 : mes.optDouble("vendido", 0) - mes.optDouble("gastado", 0);
        int dias = Logica.diasDeTrabajoQuedan(System.currentTimeMillis(), Alarmas.horaCierre(c) * 60 + Alarmas.minCierre(c));
        String t = Logica.msgCierre(h.optDouble("vendido", 0), h.optInt("cobros", 0), h.optDouble("gastado", 0), mes == null ? 0 : meta, llevado, dias);
        p.edit().putString("cierre_texto", t).putString("cierre_dia", dia).remove("cierre_para").apply();
        Avisos.cierre(c, t);
        return false;
    }

    /** Trae la agenda, pone los avisos de citas y, de día, avisa lo que se está acabando (una vez al día por producto). */
    static JSONObject revisar(Context c) {
        JSONObject r = Zeus.agenda(c);
        if (!r.has("citas")) return r;
        Alarmas.programarCitas(c, r.optJSONArray("citas"));
        JSONArray bajo = r.optJSONArray("bajo");
        if (bajo == null || bajo.length() == 0 || !Logica.esDeDia(System.currentTimeMillis())) return r;
        SharedPreferences p = Red.prefs(c);
        String hoy = Zeus.diaSV();
        Set<String> avisados = new HashSet<String>();
        if (hoy.equals(p.getString("inventario_dia", ""))) avisados.addAll(p.getStringSet("inventario_avisados", new HashSet<String>()));
        StringBuilder sb = new StringBuilder();
        boolean hayNuevo = false;
        for (int i = 0; i < bajo.length(); i++) {
            JSONObject o = bajo.optJSONObject(i);
            if (o == null) continue;
            String n = o.optString("n");
            if (avisados.add(n)) hayNuevo = true;
            if (sb.length() > 0) sb.append(", ");
            sb.append(n).append(" (").append(o.optInt("stock")).append(")");
        }
        if (hayNuevo) {
            p.edit().putString("inventario_dia", hoy).putStringSet("inventario_avisados", avisados).apply();
            Avisos.inventario(c, sb.toString());
        }
        return r;
    }
}
