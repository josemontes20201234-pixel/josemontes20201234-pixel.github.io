package com.josemontes.mateo;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Trabajo en segundo plano: la revisión de cada media hora, los avisos del agente de correos y el texto del resumen de la mañana. */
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
                else if (p.getJobId() == Alarmas.JOB_CORREOS) correos(this);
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
        String correosHoy = correosDeHoy(c);
        if (!correosHoy.isEmpty()) t += " " + correosHoy;
        p.edit().putString("cierre_texto", t).putString("cierre_dia", dia).remove("cierre_para").apply();
        Avisos.cierre(c, t);
        return false;
    }

    /** ¿Hay correos conectados? (lo que guardó Ajustes › Correos la última vez). Sin correos no se pregunta nada al servidor. */
    private static boolean hayCorreos(Context c) {
        try { return new JSONObject(Red.prefs(c).getString("correo_estado", "{}")).optBoolean("cliente"); } catch (Exception e) { return false; }
    }

    /** Lo nuevo que hizo el agente de correos desde el último aviso: un solo aviso con todo. */
    static void correos(Context c) {
        if (!hayCorreos(c)) return;
        SharedPreferences p = Red.prefs(c);
        long desde = p.getLong("correo_aviso_t", 0);
        if (desde <= 0) desde = System.currentTimeMillis() - 30 * 60000L; // la primera vez, solo lo reciente
        JSONArray e = Zeus.actividad(c, desde).optJSONArray("entradas");
        if (e == null) return;
        List<String[]> nuevas = new ArrayList<String[]>();
        long ultima = desde;
        for (int i = 0; i < e.length(); i++) {
            JSONObject o = e.optJSONObject(i);
            if (o == null || o.optLong("t") <= desde) continue;
            ultima = Math.max(ultima, o.optLong("t"));
            nuevas.add(new String[]{o.optString("accion"), o.optString("de"), o.optString("asunto"), o.optString("motivo"), o.optString("texto")});
        }
        p.edit().putLong("correo_aviso_t", ultima).apply();
        String[] a = Logica.avisoCorreos(nuevas);
        if (a.length == 2) Avisos.correos(c, a[0], a[1]);
    }

    /** Para el cierre: cuántos correos contestó solo el agente hoy y cuántos le dejó a Jose. */
    static String correosDeHoy(Context c) {
        if (!hayCorreos(c)) return "";
        JSONArray e = Zeus.actividad(c, Logica.inicioDiaSV(System.currentTimeMillis())).optJSONArray("entradas");
        if (e == null) return "";
        int respondidos = 0, preguntas = 0;
        for (int i = 0; i < e.length(); i++) {
            JSONObject o = e.optJSONObject(i);
            if (o == null) continue;
            if ("respondio".equals(o.optString("accion"))) respondidos++;
            else if ("pregunta".equals(o.optString("accion"))) preguntas++;
        }
        return Logica.correosDelDia(respondidos, preguntas);
    }

    /**
     * Para la oficina (gratis: no usa Claude): cuántos correos contestó solo el agente hoy y cuántos le dejó a Jose,
     * y los de Hacienda, CNR y bancos que le dejó en los últimos 7 días.
     */
    static void contarCorreosDeHoy(Context c) {
        if (!hayCorreos(c)) return;
        long ahora = System.currentTimeMillis(), hoy = Logica.inicioDiaSV(ahora);
        JSONArray e = Zeus.actividad(c, ahora - 7 * Logica.DIA).optJSONArray("entradas");
        if (e == null) return;
        int respondidos = 0, dejados = 0, hacienda = 0, cnr = 0, bancos = 0;
        for (int i = 0; i < e.length(); i++) {
            JSONObject o = e.optJSONObject(i);
            if (o == null) continue;
            boolean responde = "respondio".equals(o.optString("accion"));
            if (o.optLong("t") >= hoy) { if (responde) respondidos++; else dejados++; }
            if (responde) continue;
            String tr = Logica.tramite(o.optString("de"), o.optString("asunto"));
            if ("hacienda".equals(tr)) hacienda++;
            else if ("cnr".equals(tr)) cnr++;
            else if ("bancos".equals(tr)) bancos++;
        }
        Red.prefs(c).edit().putString("oficina_correo_dia", Zeus.diaSV()).putInt("oficina_respondidos", respondidos).putInt("oficina_dejados", dejados)
                .putInt("legal_hacienda", hacienda).putInt("legal_cnr", cnr).putInt("legal_bancos", bancos).apply();
    }

    /**
     * Para los Programadores de la oficina: la última corrida de cada compilación en GitHub (el repositorio es público,
     * se lee sin clave). Una sola consulta, no más de una vez cada 10 minutos.
     */
    static void github(Context c) {
        SharedPreferences p = Red.prefs(c);
        long ahora = System.currentTimeMillis();
        if (ahora - p.getLong("gh_hora", 0) < 10 * Logica.MIN) return;
        java.net.HttpURLConnection h = null;
        try {
            h = (java.net.HttpURLConnection) new java.net.URL(REPO_RUNS).openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("User-Agent", "Zeus");
            if (h.getResponseCode() != 200) return;
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = h.getInputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            }
            JSONArray runs = new JSONObject(b.toString("UTF-8")).optJSONArray("workflow_runs");
            if (runs == null) return;
            JSONObject ultimas = new JSONObject();
            for (int i = 0; i < runs.length(); i++) { // vienen de la más nueva a la más vieja: se queda la primera de cada archivo
                JSONObject r = runs.optJSONObject(i);
                if (r == null) continue;
                String path = r.optString("path"), archivo = path.substring(path.lastIndexOf('/') + 1);
                if (archivo.isEmpty() || ultimas.has(archivo)) continue;
                long t = 0;
                try { t = java.time.Instant.parse(r.optString("updated_at")).toEpochMilli(); } catch (RuntimeException ignored) {}
                ultimas.put(archivo, new JSONObject().put("s", r.optString("status")).put("c", r.optString("conclusion"))
                        .put("n", r.optInt("run_number")).put("t", t));
            }
            p.edit().putString("gh_runs", ultimas.toString()).putLong("gh_hora", ahora).apply();
        } catch (Exception ignored) {
        } finally { if (h != null) h.disconnect(); }
    }

    private static final String REPO_RUNS = "https://api.github.com/repos/josemontes20201234-pixel/josemontes20201234-pixel.github.io/actions/runs?per_page=100";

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
