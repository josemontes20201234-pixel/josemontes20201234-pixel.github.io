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
 * El núcleo de Zeus en la portada: anillos que giran, una esfera de red (puntos y líneas) que gira en 3D
 * y el rayo al centro. Late y gira más rápido cuando escucha, cuando piensa y cuando habla. Tocarlo es hablarle.
 */
final class Nucleo extends View {
    static final int REPOSO = 0, ESCUCHANDO = 1, PENSANDO = 2, HABLANDO = 3;
    private static final int PUNTOS = 90;
    private static final float CERCA = 0.38f; // dos puntos se unen con una línea si están así de cerca (en la esfera de radio 1)

    private final Paleta p;
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG),
            red = new Paint(Paint.ANTI_ALIAS_FLAG), punto = new Paint(Paint.ANTI_ALIAS_FLAG),
            centro = new Paint(Paint.ANTI_ALIAS_FLAG), rayo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path forma = new Path();
    private final RectF caja = new RectF();
    private final float d;
    private final long inicio = SystemClock.uptimeMillis();
    // la esfera: puntos fijos (x, y, z) y las parejas que se unen
    private final float[] ex = new float[PUNTOS], ey = new float[PUNTOS], ez = new float[PUNTOS];
    private final float[] px = new float[PUNTOS], py = new float[PUNTOS], pz = new float[PUNTOS];
    private final int[] lados;
    private int estado = REPOSO;
    private float nivel = -1f, nivelSuave = 0f; // el volumen de la voz mientras escucha (0 a 1)
    private boolean vivo = true;
    private float giro1, giro2, giro3, giroEsfera;
    private long ultimo;

    Nucleo(Context c, Paleta paleta) {
        super(c);
        p = paleta;
        d = c.getResources().getDisplayMetrics().density;
        linea.setStyle(Paint.Style.STROKE);
        linea.setStrokeCap(Paint.Cap.ROUND);
        red.setStyle(Paint.Style.STROKE);
        red.setStrokeWidth(0.8f * d);
        red.setColor(p.brillo);
        punto.setColor(p.texto);
        setClickable(true);
        setFocusable(true);
        setContentDescription("Hablale a Zeus");
        // puntos repartidos parejo sobre la esfera (espiral de Fibonacci)
        double oro = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < PUNTOS; i++) {
            float y = 1f - (i / (float) (PUNTOS - 1)) * 2f, r = (float) Math.sqrt(1 - y * y);
            double a = oro * i;
            ex[i] = (float) Math.cos(a) * r; ey[i] = y; ez[i] = (float) Math.sin(a) * r;
        }
        int[] tmp = new int[PUNTOS * PUNTOS];
        int n = 0;
        for (int i = 0; i < PUNTOS; i++)
            for (int j = i + 1; j < PUNTOS; j++) {
                float dx = ex[i] - ex[j], dy = ey[i] - ey[j], dz = ez[i] - ez[j];
                if (dx * dx + dy * dy + dz * dz < CERCA * CERCA) { tmp[n++] = i; tmp[n++] = j; }
            }
        lados = new int[n];
        System.arraycopy(tmp, 0, lados, 0, n);
    }

    void estado(int e) { estado = e; if (e != ESCUCHANDO) { nivel = -1f; nivelSuave = 0f; } invalidate(); }

    /** El volumen de tu voz mientras Zeus escucha (de 0 a 1): el núcleo late con él. */
    void nivel(float n) { nivel = Math.max(0f, Math.min(1f, n)); }

    int estado() { return estado; }

    /** Sin pantalla a la vista no se dibuja (ahorra batería). */
    void pausar() { vivo = false; }

    void seguir() { vivo = true; ultimo = 0; invalidate(); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) / 2f;
        halo.setShader(new RadialGradient(cx, cy, r, new int[]{Paleta.conAlfa(p.acento, 0x66), Paleta.conAlfa(p.acento, 0x22), Paleta.conAlfa(p.acento, 0)},
                new float[]{0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        centro.setShader(new RadialGradient(cx, cy, r * 0.47f, new int[]{Paleta.conAlfa(p.acento, 0x55), Paleta.conAlfa(p.borde, 0xCC), Paleta.conAlfa(p.fondo, 0xE6)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        // el mismo rayo del ícono, en una grilla de 24
        float lado = r * 0.40f, e = lado / 24f, ox = cx - lado / 2f + r * 0.008f, oy = cy - lado / 2f;
        float[][] q = {{13, 2}, {4.5f, 13.5f}, {11, 13.5f}, {10, 22}, {19.5f, 10.5f}, {13, 10.5f}};
        forma.reset();
        forma.moveTo(ox + q[0][0] * e, oy + q[0][1] * e);
        for (int i = 1; i < q.length; i++) forma.lineTo(ox + q[i][0] * e, oy + q[i][1] * e);
        forma.close();
        rayo.setShader(new LinearGradient(0, oy, 0, oy + lado, new int[]{p.texto, p.brillo, p.acento}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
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
        giroEsfera = (giroEsfera + 0.35f * vel * dt) % (float) (2 * Math.PI);
        float latido; // de 0 a 1
        switch (estado) {
            case ESCUCHANDO:
                if (nivel >= 0f) { nivelSuave += (nivel - nivelSuave) * 0.25f; latido = Math.min(1f, 0.2f + nivelSuave); }
                else latido = 0.5f + 0.5f * (float) Math.sin(t * 2 * Math.PI / 0.9);
                break;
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
        linea.setColor(p.acento);
        linea.setAlpha(200);
        arcos(c, cx, cy, r * 0.93f, giro1, 3, 62f);

        // 3) anillo del medio: círculo fino y dos arcos brillantes que giran al revés
        linea.setStrokeWidth(1f * d);
        linea.setColor(p.medio);
        linea.setAlpha(170);
        c.drawCircle(cx, cy, r * 0.82f, linea);
        linea.setStrokeWidth(3f * d);
        linea.setColor(p.brillo);
        linea.setAlpha(230);
        arcos(c, cx, cy, r * 0.82f, giro2, 2, 34f);

        // 4) marcas como de reloj
        linea.setStrokeWidth(1.5f * d);
        linea.setColor(p.acento);
        c.save();
        c.rotate(giro3, cx, cy);
        for (int i = 0; i < 60; i++) {
            linea.setAlpha(i % 5 == 0 ? 220 : 90);
            float r1 = r * 0.72f, r2 = r * (i % 5 == 0 ? 0.67f : 0.695f);
            double a = Math.toRadians(i * 6);
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            c.drawLine(cx + cos * r1, cy + sin * r1, cx + cos * r2, cy + sin * r2, linea);
        }
        c.restore();

        // 5) la esfera de red, que respira
        float esc = 1f + 0.035f * latido + (estado == REPOSO ? 0f : 0.03f), rs = r * 0.56f * esc;
        c.drawCircle(cx, cy, rs * 1.02f, centro);
        float ca = (float) Math.cos(giroEsfera), sa = (float) Math.sin(giroEsfera), inc = 0.42f, ci = (float) Math.cos(inc), si = (float) Math.sin(inc);
        for (int i = 0; i < PUNTOS; i++) {
            float x = ex[i] * ca + ez[i] * sa, z = -ex[i] * sa + ez[i] * ca;
            float y = ey[i] * ci - z * si, z2 = ey[i] * si + z * ci;
            px[i] = cx + x * rs; py[i] = cy + y * rs; pz[i] = z2;
        }
        for (int k = 0; k < lados.length; k += 2) {
            int i = lados[k], j = lados[k + 1];
            float prof = (pz[i] + pz[j]) / 2f; // -1 atrás, 1 adelante
            red.setAlpha((int) (35 + (110 + 60 * latido) * (prof + 1f) / 2f));
            c.drawLine(px[i], py[i], px[j], py[j], red);
        }
        for (int i = 0; i < PUNTOS; i++) {
            float f = (pz[i] + 1f) / 2f;
            punto.setAlpha((int) (70 + 185 * f));
            c.drawCircle(px[i], py[i], (0.9f + 1.6f * f) * d, punto);
        }
        linea.setStrokeWidth(1.5f * d);
        linea.setColor(p.acento);
        linea.setAlpha(200);
        if (Build.VERSION.SDK_INT >= 28) linea.setShadowLayer(8f * d * (0.5f + latido), 0, 0, p.acento);
        c.drawCircle(cx, cy, rs * 1.02f, linea);
        linea.clearShadowLayer();

        // 5b) mientras escucha: ondas que salen de la esfera, más fuertes cuanto más alto hablás
        if (estado == ESCUCHANDO) {
            linea.setStrokeWidth(2f * d);
            linea.setColor(p.brillo);
            for (int k = 0; k < 3; k++) {
                float f = (t * 0.9f + k / 3f) % 1f;
                linea.setAlpha((int) ((1f - f) * (90 + 150 * latido)));
                c.drawCircle(cx, cy, rs * (1.04f + f * 0.62f), linea);
            }
        }

        // 6) el rayo con su brillo
        c.save();
        c.scale(esc, esc, cx, cy);
        if (Build.VERSION.SDK_INT >= 28) rayo.setShadowLayer(12f * d * (0.6f + latido), 0, 0, p.acento);
        c.drawPath(forma, rayo);
        c.restore();

        if (vivo) postInvalidateOnAnimation();
    }

    private void arcos(Canvas c, float cx, float cy, float radio, float desde, int n, float largo) {
        caja.set(cx - radio, cy - radio, cx + radio, cy + radio);
        for (int i = 0; i < n; i++) c.drawArc(caja, desde + i * (360f / n), largo, false, linea);
    }
}
