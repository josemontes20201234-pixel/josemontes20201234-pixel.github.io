package com.josemontes.mateo;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.util.Log;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * El efecto del Holograma 3D: cuando movés el teléfono, las cajitas se inclinan un poquito (hasta 9°)
 * y el fondo se corre al revés, como si flotaran. La posición «derecha» se va acomodando sola a como
 * sostenés el teléfono, así que en reposo todo queda plano. Usa el sensor de giro (sin brújula) y solo
 * mientras la app está a la vista.
 */
final class Inclinacion implements SensorEventListener {
    private static final float TOPE = 9f;

    private final SensorManager sm;
    private final Sensor sensor;
    private final float d;
    private final List<View> vistas = new ArrayList<>();
    private View fondo;
    private final float[] q = new float[4], qBase = new float[4], rot = new float[9], rotBase = new float[9], cambio = new float[3];
    private boolean hayBase, activa;
    private float x, y, xPintado, yPintado;

    Inclinacion(Context c) {
        sm = c.getSystemService(SensorManager.class);
        sensor = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        d = c.getResources().getDisplayMetrics().density;
    }

    /** Una vista que se inclina (las cajitas). */
    void agregar(View v) {
        v.setCameraDistance(9000 * d);
        vistas.add(v);
    }

    /** El fondo, que se corre al revés (efecto de profundidad). */
    void fondo(View v) { fondo = v; }

    void empezar() {
        if (activa || sm == null || sensor == null) return;
        hayBase = false;
        activa = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI); // unas 16 veces por segundo: suave y liviano
    }

    void parar() {
        if (sm != null && activa) sm.unregisterListener(this);
        activa = false;
        x = 0; y = 0;
        aplicar();
    }

    /** Si algo falla con el sensor, el holograma se queda quieto (nunca se cierra la app por esto). */
    private void fallo(RuntimeException e) {
        Log.w("Zeus", "Inclinación apagada", e);
        parar();
    }

    @Override
    public void onSensorChanged(SensorEvent ev) {
        try { girar(ev); } catch (RuntimeException e) { fallo(e); }
    }

    private void girar(SensorEvent ev) {
        if (ev.values.length < 3) return;
        q[0] = ev.values[0]; q[1] = ev.values[1]; q[2] = ev.values[2];
        q[3] = ev.values.length > 3 ? ev.values[3] : (float) Math.sqrt(Math.max(0, 1 - q[0] * q[0] - q[1] * q[1] - q[2] * q[2]));
        if (!hayBase) { System.arraycopy(q, 0, qBase, 0, 4); hayBase = true; }
        // q y -q son el mismo giro: se alinean antes de promediar
        float punto = q[0] * qBase[0] + q[1] * qBase[1] + q[2] * qBase[2] + q[3] * qBase[3];
        if (punto < 0) for (int i = 0; i < 4; i++) q[i] = -q[i];
        float n = 0;
        for (int i = 0; i < 4; i++) { qBase[i] += (q[i] - qBase[i]) * 0.008f; n += qBase[i] * qBase[i]; }
        n = (float) Math.sqrt(n);
        if (n > 0) for (int i = 0; i < 4; i++) qBase[i] /= n;
        SensorManager.getRotationMatrixFromVector(rot, q);
        SensorManager.getRotationMatrixFromVector(rotBase, qBase);
        SensorManager.getAngleChange(cambio, rot, rotBase); // [z, x, y] en radianes, respecto a la posición «derecha»
        float tx = limitar((float) Math.toDegrees(cambio[2]) * 0.6f), ty = limitar((float) Math.toDegrees(cambio[1]) * 0.6f);
        x += (tx - x) * 0.35f;
        y += (ty - y) * 0.35f;
        // solo se redibuja si cambió de verdad (el sensor tiembla aunque el teléfono esté quieto)
        if (Math.abs(x - xPintado) >= 0.15f || Math.abs(y - yPintado) >= 0.15f) aplicar();
    }

    private void aplicar() {
        xPintado = x; yPintado = y;
        for (View v : vistas) { v.setRotationY(x); v.setRotationX(-y); }
        if (fondo != null) { fondo.setTranslationX(-x * 1.3f * d); fondo.setTranslationY(y * 1.3f * d); }
    }

    private static float limitar(float a) { return Math.max(-TOPE, Math.min(TOPE, a)); }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
