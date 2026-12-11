package com.josemontes.mateo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Recibe las alarmas de Zeus y el encendido del teléfono (para volver a poner las alarmas).
 * Aquí no se usa internet: el aviso sale al instante y el texto del resumen lo trae Revisor en segundo plano.
 */
public class Receptor extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (Alarmas.MANANA.equals(a)) {
            Avisos.manana(c, null, Logica.esLunesSV(System.currentTimeMillis()));
            Alarmas.programarManana(c);
            if (Zeus.resumenDeHoy(c) == null) Alarmas.pedirResumenLuego(c);
        } else if (Alarmas.CIERRE.equals(a)) {
            // se anota de qué día es: si los números llegan hasta mañana (sin internet), ya no se avisa con números de otro día
            Red.prefs(c).edit().putString("cierre_para", Zeus.diaSV()).apply();
            Alarmas.pedirCierreLuego(c);
            Alarmas.programarCierre(c);
        } else if (Alarmas.CITA.equals(a)) {
            Avisos.cita(c, i.getLongExtra("t", 0), i.getStringExtra("nombre"), i.getStringExtra("servicio"), i.getStringExtra("tel"));
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            Alarmas.programarTodo(c);
            try {
                JSONArray citas = new JSONObject(Red.prefs(c).getString("agenda", "{}")).optJSONArray("citas");
                Alarmas.programarCitas(c, citas);
            } catch (Exception ignored) {}
        }
    }
}
