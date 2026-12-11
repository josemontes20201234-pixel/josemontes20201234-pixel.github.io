package com.josemontes.mateo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Los recordatorios por voz («Zeus, recordame comprar navajas mañana a las 9»): Zeus devuelve el texto y la hora,
 * se guardan en el teléfono y suenan a su hora con un aviso. No salen del teléfono ni le avisan a nadie más.
 */
final class Recordatorios {
    private Recordatorios() {}

    private static JSONArray todos(Context c) {
        try { return new JSONArray(Red.prefs(c).getString("recordatorios", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    /** Agrega uno (si no está repetido: mismo texto a la misma hora) y lo deja programado. */
    static void agregar(Context c, String texto, long t) {
        String tx = texto == null ? "" : texto.trim();
        if (tx.isEmpty() || t <= System.currentTimeMillis()) return;
        JSONArray a = todos(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optLong("t") == t && tx.equals(o.optString("texto"))) return;
        }
        SharedPreferences p = Red.prefs(c);
        int id = p.getInt("recordatorio_sig", 1);
        try { a.put(new JSONObject().put("id", id).put("t", t).put("texto", tx)); } catch (Exception e) { return; }
        p.edit().putInt("recordatorio_sig", id + 1).putString("recordatorios", a.toString()).apply();
        Alarmas.programarRecordatorio(c, id, t, tx);
    }

    /** Jose lo quitó de la lista: se borra y no suena. */
    static void quitar(Context c, int id) {
        borrar(c, id);
        Alarmas.quitarRecordatorio(c, id);
    }

    /** Ya sonó: se borra de la lista. */
    static void sono(Context c, int id) { borrar(c, id); }

    private static void borrar(Context c, int id) {
        JSONArray a = todos(c), b = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optInt("id") != id) b.put(o);
        }
        Red.prefs(c).edit().putString("recordatorios", b.toString()).apply();
    }

    /** Los que todavía no suenan, en orden de hora. */
    static List<JSONObject> pendientes(Context c) {
        long ahora = System.currentTimeMillis();
        List<JSONObject> l = new ArrayList<>();
        JSONArray a = todos(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optLong("t") > ahora) l.add(o);
        }
        l.sort((x, y) -> Long.compare(x.optLong("t"), y.optLong("t")));
        return l;
    }

    /** Los que tenían que sonar mientras el teléfono estaba apagado (hasta 12 horas atrás). */
    static List<JSONObject> atrasados(Context c) {
        long ahora = System.currentTimeMillis();
        List<JSONObject> l = new ArrayList<>();
        JSONArray a = todos(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optLong("t") <= ahora && o.optLong("t") > ahora - 12 * Logica.HORA) l.add(o);
        }
        return l;
    }
}
