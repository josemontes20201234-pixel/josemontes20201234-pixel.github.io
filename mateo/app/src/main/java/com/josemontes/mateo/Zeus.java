package com.josemontes.mateo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Las rutas de Zeus en el servidor de Leo (/zeus/…). Todo se llama fuera del hilo principal. */
final class Zeus {
    private Zeus() {}

    /** «meta»: la meta del mes de Jose (ventas − gastos), para que Zeus sepa de cuánto es si le pregunta cómo va. */
    /** «wa»: si Zeus tiene acceso a los WhatsApp y los mensajes recientes (solo de este teléfono; el servidor no los guarda). */
    /** «llamada»: si es una llamada de voz (respuestas de plática, más cortas y rápidas). */
    /** «manos»: si Zeus puede manejar el teléfono (Control activado en Accesibilidad): entonces puede devolver {"manos": {"meta": …}}. */
    static JSONObject chat(Context c, String texto, JSONArray historial, double meta, JSONObject wa, boolean llamada, boolean manos) {
        JSONObject b = new JSONObject();
        try {
            b.put("texto", texto);
            if (historial != null) b.put("historial", historial);
            if (meta > 0) b.put("meta", meta);
            if (wa != null) b.put("wa", wa);
            b.put("cerebro", cerebro(c));
            b.put("personalidad", personalidad(c));
            if (llamada) b.put("llamada", true);
            if (manos) b.put("manos", true);
        } catch (Exception ignored) {}
        return revisar(c, Red.post(c, "/zeus/chat", b));
    }

    /** El cerebro que escogió Jose en Ajustes: rapido (Sonnet), potente (Opus) o maximo (Fable). */
    static String cerebro(Context c) { return Logica.cerebroValido(Red.prefs(c).getString("cerebro", "")); }

    /** Cómo le habla Zeus: jarvis, formal o amigo. */
    static String personalidad(Context c) { return Logica.personalidadValida(Red.prefs(c).getString("personalidad", "")); }

    /** El tope del mes de Zeus: tope 0 solo lo consulta; 3, 5, 10, 20 o 30 lo cambia. */
    static JSONObject ajustes(Context c, int tope) {
        JSONObject b = new JSONObject();
        try { if (tope > 0) b.put("tope", tope); } catch (Exception ignored) {}
        JSONObject r = Red.post(c, "/zeus/ajustes", b);
        if (r != null && r.has("tope")) Red.prefs(c).edit().putFloat("limite", (float) r.optDouble("tope", 3)).apply();
        return r == null ? new JSONObject() : r;
    }

    /** Los correos de Gmail (con la app de Google de Jose): «estado», «google/llave», «conectar», «quitar» o «agente». */
    static JSONObject correo(Context c, String que, JSONObject cuerpo) {
        return Red.post(c, "/zeus/correo/" + que, cuerpo);
    }

    /** Lo que hizo el agente de correos después de «desde» (contestó solo o se lo dejó a Jose). Gratis: no usa Claude. */
    static JSONObject actividad(Context c, long desde) {
        JSONObject b = new JSONObject();
        try { b.put("desde", desde); } catch (Exception ignored) {}
        return Red.post(c, "/zeus/correo/actividad", b);
    }

    static JSONObject confirmar(Context c, String id, boolean si) {
        JSONObject b = new JSONObject();
        try { b.put("id", id); b.put("si", si); } catch (Exception ignored) {}
        return Red.post(c, "/zeus/confirmar", b);
    }

    static JSONObject resumen(Context c, String tipo) {
        JSONObject b = new JSONObject();
        try { b.put("tipo", tipo); b.put("personalidad", personalidad(c)); } catch (Exception ignored) {}
        return revisar(c, Red.post(c, "/zeus/resumen", b));
    }

    static JSONObject agenda(Context c) {
        JSONObject r = revisar(c, Red.post(c, "/zeus/agenda", null));
        if (r.has("citas")) {
            Red.prefs(c).edit().putString("agenda", r.toString()).putLong("agenda_hora", System.currentTimeMillis()).apply();
            ZeusWidget.actualizar(c);
        }
        return r;
    }

    private static String fechaSV(String patron, long t) {
        SimpleDateFormat f = new SimpleDateFormat(patron, Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT-06:00"));
        return f.format(new Date(t));
    }
    static String mesSV() { return fechaSV("yyyy-MM", System.currentTimeMillis()); }
    static String diaSV() { return diaSV(System.currentTimeMillis()); }
    static String diaSV(long t) { return fechaSV("yyyy-MM-dd", t); }

    /** Avisa cuando Zeus cruza cada cuarto de su tope (25, 50, 75 y 100 %) y cuando Anthropic se queda sin saldo. */
    static JSONObject revisar(Context c, JSONObject r) {
        if (r == null) return new JSONObject();
        SharedPreferences p = Red.prefs(c);
        if (r.has("gastado")) {
            double g = r.optDouble("gastado", 0), lim = r.optDouble("limite", 3);
            String mes = mesSV();
            double antes = p.getFloat("gastado:" + mes, 0f);
            int u = Logica.umbralNuevo(antes, g, lim);
            SharedPreferences.Editor e = p.edit().putFloat("gastado:" + mes, (float) g).putFloat("limite", (float) lim);
            if (u > p.getInt("umbral:" + mes, 0)) { e.putInt("umbral:" + mes, u); Avisos.presupuesto(c, u, g, lim); }
            e.apply();
        }
        if (r.optBoolean("sin_saldo")) {
            long ahora = System.currentTimeMillis();
            if (ahora - p.getLong("aviso_saldo", 0) > 6 * Logica.HORA) { p.edit().putLong("aviso_saldo", ahora).apply(); Avisos.sinSaldo(c); }
        }
        return r;
    }

    /**
     * El resumen de la mañana (o el de la semana, los lunes). Solo un resumen de verdad (ok) se guarda como el de hoy;
     * con «avisar» además deja la notificación con el texto. Devuelve la respuesta tal cual para mostrar lo que haya.
     */
    static JSONObject pedirResumen(Context c, boolean avisar) {
        boolean semana = Logica.esLunesSV(System.currentTimeMillis());
        JSONObject r = resumen(c, semana ? "semana" : "manana");
        String t = r.optString("texto", "");
        if (r.optBoolean("ok") && !t.isEmpty()) {
            Red.prefs(c).edit().putString("resumen_dia", diaSV()).putString("resumen_texto", t).apply();
            if (avisar) Avisos.manana(c, t, semana);
        }
        return r;
    }

    /** El resumen de hoy si ya se pidió, o null. */
    static String resumenDeHoy(Context c) {
        SharedPreferences p = Red.prefs(c);
        return diaSV().equals(p.getString("resumen_dia", "")) ? p.getString("resumen_texto", null) : null;
    }
}
