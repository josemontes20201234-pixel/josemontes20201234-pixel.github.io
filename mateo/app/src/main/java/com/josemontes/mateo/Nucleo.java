package com.josemontes.mateo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

/**
 * El núcleo de Zeus en la portada: anillos que giran y un rayo que late.
 * Late más fuerte y gira más rápido cuando escucha, cuando piensa y cuando habla. Tocarlo es hablarle a Zeus.
 */
final class Nucleo extends View {
    static final int REPOSO = 0, ESCUCHANDO = 1, PENSANDO = 2, HABLANDO = 3;
    private static final int LIMA = 0xFFC7F45B, LIMA2 = 0xFF8FD728, MUSGO = 0xFF4A7C0E, BOSQUE = 0xFF1F3D0D, FONDO = 0xFF0B1405, CLARO = 0xFFEAFED6;

    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG),
            disco = new Paint(Paint.ANTI_ALIAS_FLAG), rayo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path forma = new Path();
    private final RectF caja = new RectF();
    private final float d;
    private final long inicio = SystemClock.uptimeMillis();
    private int estado = REPOSO;
    private boolean vivo = true;
    private float giro1, giro2, giro3;
    private long ultimo;

    Nucleo(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        linea.setStyle(Paint.Style.STROKE);
        linea.setStrokeCap(Paint.Cap.ROUND);
        setClickable(true);
        setFocusable(true);
        setContentDescription("Hablale a Zeus");
    }

    void estado(int e) { estado = e; invalidate(); }

    int estado() { return estado; }

    /** Sin pantalla a la vista no se dibuja (ahorra batería). */
    void pausar() { vivo = false; }

    void seguir() { vivo = true; ultimo = 0; invalidate(); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f;
        halo.setShader(new RadialGradient(cx, cy, r, new int[]{0x668FD728, 0x228FD728, 0x008FD728}, new float[]{0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        disco.setShader(new RadialGradient(cx, cy - r * 0.12f, r * 0.5f, new int[]{BOSQUE, FONDO}, null, Shader.TileMode.CLAMP));
        // el mismo rayo del ícono, en una grilla de 24
        float lado = r * 0.62f, e = lado / 24f, ox = cx - lado / 2f + r * 0.01f, oy = cy - lado / 2f;
        float[][] p = {{13, 2}, {4.5f, 13.5f}, {11, 13.5f}, {10, 22}, {19.5f, 10.5f}, {13, 10.5f}};
        forma.reset();
        forma.moveTo(ox + p[0][0] * e, oy + p[0][1] * e);
        for (int i = 1; i < p.length; i++) forma.lineTo(ox + p[i][0] * e, oy + p[i][1] * e);
        forma.close();
        rayo.setShader(new LinearGradient(0, oy, 0, oy + lado, new int[]{CLARO, LIMA, LIMA2}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        long ahora = SystemClock.uptimeMillis();
        float dt = ultimo == 0 ? 0f : Math.min(0.1f, (ahora - ultimo) / 1000f);
        ultimo = ahora;
        float t = (ahora - inicio) / 1000f;
        float vel = estado == PENSANDO ? 4f : estado == ESCUCHANDO ? 2f : estado == HABLANDO ? 1.5f : 1f;
        giro1 = (giro1 + 18f * vel * dt) % 360f;
        giro2 = (giro2 - 30f * vel * dt) % 360f;
        giro3 = (giro3 + 6f * vel * dt) % 360f;
        float latido; // de 0 a 1
        switch (estado) {
            case ESCUCHANDO: latido = 0.5f + 0.5f * (float) Math.sin(t * 2 * Math.PI / 0.9); break;
            case PENSANDO: latido = 0.6f + 0.4f * (float) Math.sin(t * 2 * Math.PI / 0.6); break;
            case HABLANDO: latido = Math.max(0f, Math.min(1f, 0.55f + 0.3f * (float) Math.sin(t * 13) + 0.2f * (float) Math.sin(t * 7.3 + 1))); break;
            default: latido = 0.5f + 0.5f * (float) Math.sin(t * 2 * Math.PI / 4);
        }
        float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f;

        // 1) resplandor de fondo
        halo.setAlpha((int) (140 + 115 * latido));
        c.drawCircle(cx, cy, r, halo);

        // 2) anillo de afuera: tres arcos
        linea.clearShadowLayer();
        linea.setStrokeWidth(2.5f * d);
        linea.setColor(LIMA2);
        linea.setAlpha(200);
        arcos(c, cx, cy, r * 0.9f, giro1, 3, 62f);

        // 3) anillo del medio: círculo fino y dos arcos brillantes que giran al revés
        linea.setStrokeWidth(1f * d);
        linea.setColor(MUSGO);
        linea.setAlpha(170);
        c.drawCircle(cx, cy, r * 0.78f, linea);
        linea.setStrokeWidth(3f * d);
        linea.setColor(LIMA);
        linea.setAlpha(230);
        arcos(c, cx, cy, r * 0.78f, giro2, 2, 34f);

        // 4) marcas como de reloj
        linea.setStrokeWidth(1.5f * d);
        linea.setColor(LIMA2);
        c.save();
        c.rotate(giro3, cx, cy);
        for (int i = 0; i < 60; i++) {
            linea.setAlpha(i % 5 == 0 ? 220 : 90);
            float r1 = r * 0.665f, r2 = r * (i % 5 == 0 ? 0.61f : 0.635f);
            double a = Math.toRadians(i * 6);
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            c.drawLine(cx + cos * r1, cy + sin * r1, cx + cos * r2, cy + sin * r2, linea);
        }
        c.restore();

        // 5) el disco del centro respira
        float esc = 1f + 0.035f * latido + (estado == REPOSO ? 0f : 0.03f);
        c.save();
        c.scale(esc, esc, cx, cy);
        c.drawCircle(cx, cy, r * 0.5f, disco);
        linea.setStrokeWidth(2f * d);
        linea.setColor(LIMA2);
        linea.setAlpha(255);
        if (Build.VERSION.SDK_INT >= 28) linea.setShadowLayer(8f * d * (0.5f + latido), 0, 0, LIMA2);
        c.drawCircle(cx, cy, r * 0.5f, linea);
        linea.clearShadowLayer();

        // 6) el rayo con su brillo
        if (Build.VERSION.SDK_INT >= 28) rayo.setShadowLayer(10f * d * (0.6f + latido), 0, 0, LIMA2);
        c.drawPath(forma, rayo);
        c.restore();

        if (vivo) postInvalidateOnAnimation();
    }

    private void arcos(Canvas c, float cx, float cy, float radio, float desde, int n, float largo) {
        caja.set(cx - radio, cy - radio, cx + radio, cy + radio);
        for (int i = 0; i < n; i++) c.drawArc(caja, desde + i * (360f / n), largo, false, linea);
    }
}
