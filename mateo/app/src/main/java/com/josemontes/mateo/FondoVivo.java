package com.josemontes.mateo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * El fondo de los estilos futuristas (va detrás de todo y no se toca).
 * HUD: rejilla fina con cruces, viñeta, partículas que suben despacito y un barrido de luz de vez en cuando.
 * Cabina: líneas de circuito fijas y tres pulsos de luz que corren por ellas.
 * Holograma: piso de rejilla en perspectiva que avanza hacia vos, líneas de holograma y partículas.
 * Se anima a unos 30 cuadros por segundo y solo con la app a la vista; sin animaciones del sistema se queda quieto.
 */
final class FondoVivo extends View {
    private static final int HUD = 0, CABINA = 1, HOLO = 2;

    private final Paleta p;
    private final float d;
    private final int modo;
    private final boolean animar;
    private final Paint base = new Paint(), mancha1 = new Paint(), mancha2 = new Paint(), vineta = new Paint(),
            rejilla = new Paint(), rejillaFuerte = new Paint(), cruz = new Paint(), particula = new Paint(Paint.ANTI_ALIAS_FLAG),
            barrido = new Paint(), rayita = new Paint(), piso = new Paint(Paint.ANTI_ALIAS_FLAG), horizonte = new Paint(),
            brilloHorizonte = new Paint(), lineas = new Paint(), circuito = new Paint(Paint.ANTI_ALIAS_FLAG),
            circuitoLuz = new Paint(Paint.ANTI_ALIAS_FLAG), pulso = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path finas = new Path(), gruesas = new Path(), cruces = new Path(), circuitos = new Path(), circuitosLuz = new Path();
    private final Random azar = new Random(7);
    private final long inicio = SystemClock.uptimeMillis();
    private float[] px = new float[0], py = new float[0], pv = new float[0], pt = new float[0], pf = new float[0];
    private float[][] trazas = new float[0][];
    private final int[] pulsoTraza = {0, 0, 0};
    private final float[] pulsoPos = {0, 0, 0};
    private boolean vivo = true;
    private long ultimo;

    FondoVivo(Context c, Estilo e, Paleta paleta, boolean animar) {
        super(c);
        p = paleta;
        d = c.getResources().getDisplayMetrics().density;
        modo = e.cabina ? CABINA : e.inclina ? HOLO : HUD;
        this.animar = animar;
        rejilla.setStyle(Paint.Style.STROKE);
        rejilla.setColor(Paleta.conAlfa(p.acento, 0x14));
        rejillaFuerte.setStyle(Paint.Style.STROKE);
        rejillaFuerte.setColor(Paleta.conAlfa(p.acento, 0x26));
        cruz.setStyle(Paint.Style.STROKE);
        cruz.setStrokeWidth(Math.max(1f, d));
        cruz.setColor(Paleta.conAlfa(p.brillo, 0x4D));
        particula.setColor(p.brillo);
        rayita.setColor(Paleta.conAlfa(p.brillo, 0x2E));
        piso.setStyle(Paint.Style.STROKE);
        piso.setStrokeWidth(Math.max(1f, d));
        horizonte.setColor(Paleta.conAlfa(p.brillo, 0x66));
        circuito.setStyle(Paint.Style.STROKE);
        circuito.setStrokeWidth(1.2f * d);
        circuito.setColor(Paleta.conAlfa(p.medio, 0x52));
        circuitoLuz.setStyle(Paint.Style.STROKE);
        circuitoLuz.setStrokeWidth(1.2f * d);
        circuitoLuz.setColor(Paleta.conAlfa(p.acento, 0x3D));
        Bitmap b = Bitmap.createBitmap(1, Math.max(3, Math.round(3 * d)), Bitmap.Config.ARGB_8888);
        b.setPixel(0, 0, Paleta.conAlfa(p.brillo, 0x10));
        lineas.setShader(new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Sin la app a la vista no se dibuja (ahorra batería). */
    void pausar() { vivo = false; }

    void seguir() { vivo = true; ultimo = 0; invalidate(); }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w <= 0 || h <= 0) return;
        base.setShader(new LinearGradient(0, 0, 0, h, p.fondo, p.fondo2, Shader.TileMode.CLAMP));
        boolean cab = modo == CABINA;
        mancha1.setShader(new RadialGradient(w * 0.12f, h * 0.1f, Math.max(1f, w * 0.8f), Paleta.conAlfa(p.nube1, cab ? 0x16 : 0x30), Paleta.conAlfa(p.nube1, 0), Shader.TileMode.CLAMP));
        mancha2.setShader(new RadialGradient(w * 0.95f, h * 0.8f, Math.max(1f, w * 0.9f), Paleta.conAlfa(p.nube2, cab ? 0x14 : 0x28), Paleta.conAlfa(p.nube2, 0), Shader.TileMode.CLAMP));
        vineta.setShader(new RadialGradient(w / 2f, h * 0.42f, Math.max(w, h) * 0.78f, new int[]{0, 0, Paleta.conAlfa(p.fondo2, 0xD9)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        barrido.setShader(new LinearGradient(0, 0, 0, 44 * d, Paleta.conAlfa(p.brillo, 0), Paleta.conAlfa(p.brillo, 0x16), Shader.TileMode.CLAMP));
        float hz = h * 0.6f;
        piso.setShader(new LinearGradient(0, hz, 0, h, Paleta.conAlfa(p.acento, 0), Paleta.conAlfa(p.acento, 0x70), Shader.TileMode.CLAMP));
        brilloHorizonte.setShader(new LinearGradient(0, hz - 48 * d, 0, hz, Paleta.conAlfa(p.brillo, 0), Paleta.conAlfa(p.brillo, 0x24), Shader.TileMode.CLAMP));
        if (modo == HUD) armarRejilla(w, h);
        if (modo == CABINA) armarCircuitos(w, h);
        armarParticulas(w, h);
    }

    private void armarRejilla(int w, int h) {
        float paso = 28 * d, largo = 4 * d;
        finas.reset(); gruesas.reset(); cruces.reset();
        float x0 = (w % paso) / 2f;
        int i = 0;
        for (float x = x0; x < w; x += paso, i++) { Path t = i % 4 == 0 ? gruesas : finas; t.moveTo(x, 0); t.lineTo(x, h); }
        i = 0;
        for (float y = 0; y < h; y += paso, i++) { Path t = i % 4 == 0 ? gruesas : finas; t.moveTo(0, y); t.lineTo(w, y); }
        for (float x = x0; x < w; x += paso * 4)
            for (float y = 0; y < h; y += paso * 4) { cruces.moveTo(x - largo, y); cruces.lineTo(x + largo, y); cruces.moveTo(x, y - largo); cruces.lineTo(x, y + largo); }
    }

    /** Circuitos al azar (siempre los mismos): tramos rectos que doblan en diagonal de 45° y terminan en un punto. */
    private void armarCircuitos(int w, int h) {
        float g = 22 * d;
        int cols = Math.max(1, (int) (w / g)), filas = Math.max(1, (int) (h / g));
        circuitos.reset(); circuitosLuz.reset();
        List<float[]> lista = new ArrayList<>();
        for (int n = 0; n < 26; n++) {
            float x = azar.nextInt(cols + 1) * g, y = azar.nextInt(filas + 1) * g;
            int dir = azar.nextInt(4), tramos = 2 + azar.nextInt(4);
            List<Float> pts = new ArrayList<>();
            pts.add(x); pts.add(y);
            for (int s = 0; s < tramos; s++) {
                int largo = 2 + azar.nextInt(6);
                float dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dy = dir == 1 ? 1 : dir == 3 ? -1 : 0;
                x += dx * largo * g; y += dy * largo * g;
                pts.add(x); pts.add(y);
                int nuevo = (dir + (azar.nextBoolean() ? 1 : 3)) % 4;
                float ndx = nuevo == 0 ? 1 : nuevo == 2 ? -1 : 0, ndy = nuevo == 1 ? 1 : nuevo == 3 ? -1 : 0;
                x += (dx + ndx) * g; y += (dy + ndy) * g;
                pts.add(x); pts.add(y);
                dir = nuevo;
            }
            float[] t = new float[pts.size()];
            for (int k = 0; k < t.length; k++) t[k] = pts.get(k);
            lista.add(t);
            Path destino = n % 5 == 0 ? circuitosLuz : circuitos;
            destino.moveTo(t[0], t[1]);
            for (int k = 2; k < t.length; k += 2) destino.lineTo(t[k], t[k + 1]);
            destino.addCircle(t[t.length - 2], t[t.length - 1], 2.6f * d, Path.Direction.CW);
            destino.addRect(t[0] - 1.8f * d, t[1] - 1.8f * d, t[0] + 1.8f * d, t[1] + 1.8f * d, Path.Direction.CW);
        }
        trazas = lista.toArray(new float[0][]);
        for (int k = 0; k < pulsoTraza.length; k++) { pulsoTraza[k] = azar.nextInt(trazas.length); pulsoPos[k] = azar.nextFloat() * 200 * d; }
    }

    private void armarParticulas(int w, int h) {
        int n = modo == CABINA ? 0 : Math.round((modo == HOLO ? 26 : 38) * Math.min(1f, (w * h) / (360f * 780f * d * d)));
        if (n > 0) n = Math.max(6, n);
        px = new float[n]; py = new float[n]; pv = new float[n]; pt = new float[n]; pf = new float[n];
        for (int i = 0; i < n; i++) {
            px[i] = azar.nextFloat() * w; py[i] = azar.nextFloat() * h;
            pv[i] = (8 + azar.nextFloat() * 18) * d; pt[i] = (0.7f + azar.nextFloat() * 1.6f) * d; pf[i] = azar.nextFloat() * 6.28f;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        long ahora = SystemClock.uptimeMillis();
        float dt = ultimo == 0 || !animar ? 0f : Math.min(0.1f, (ahora - ultimo) / 1000f);
        ultimo = ahora;
        float t = (ahora - inicio) / 1000f;

        c.drawRect(0, 0, w, h, base);
        c.drawRect(0, 0, w, h, mancha1);
        c.drawRect(0, 0, w, h, mancha2);
        if (modo == HUD) {
            c.drawPath(finas, rejilla);
            c.drawPath(gruesas, rejillaFuerte);
            c.drawPath(cruces, cruz);
        } else if (modo == HOLO) {
            pisoHolografico(c, w, h, animar ? (t * 0.35f) % 1f : 0f);
        } else {
            c.drawPath(circuitos, circuito);
            c.drawPath(circuitosLuz, circuitoLuz);
            if (animar) pulsos(c, dt);
        }
        c.drawRect(0, 0, w, h, vineta);
        if (modo == HOLO) c.drawRect(0, 0, w, h, lineas);
        particulas(c, w, h, t, dt);
        if (modo == HUD && animar) { // un barrido de luz que baja cada 9 segundos
            float f = (t % 9f) / 3f;
            if (f < 1f) {
                float y = f * (h + 60 * d) - 30 * d;
                c.save();
                c.translate(0, y - 44 * d);
                c.drawRect(0, 0, w, 44 * d, barrido);
                c.restore();
                c.drawRect(0, y - Math.max(1f, d) / 2f, w, y + Math.max(1f, d) / 2f, rayita);
            }
        }
        if (vivo && animar) postInvalidateDelayed(33);
    }

    private void pisoHolografico(Canvas c, int w, int h, float fase) {
        float hz = h * 0.6f, vx = w / 2f;
        c.drawRect(0, hz - 48 * d, w, hz, brilloHorizonte);
        for (int k = -10; k <= 10; k++) c.drawLine(vx + k * w * 0.012f, hz, vx + k * w * 0.16f, h, piso);
        int m = 14;
        for (int j = 0; j < m; j++) {
            float f = (j + fase) / m, y = hz + (h - hz) * f * f;
            c.drawLine(0, y, w, y, piso);
        }
        c.drawRect(0, hz - Math.max(1f, d) / 2f, w, hz + Math.max(1f, d) / 2f, horizonte);
    }

    private void particulas(Canvas c, int w, int h, float t, float dt) {
        for (int i = 0; i < px.length; i++) {
            py[i] -= pv[i] * dt;
            if (modo == HOLO) px[i] += (float) Math.sin(t * 0.6f + pf[i]) * 5 * d * dt;
            if (py[i] < -8 * d) { py[i] = h + 8 * d; px[i] = azar.nextFloat() * w; }
            float brillo = animar ? 0.5f + 0.5f * (float) Math.sin(t * 1.6f + pf[i]) : 0.6f;
            particula.setAlpha((int) (0x30 + 0x90 * brillo));
            c.drawCircle(px[i], py[i], pt[i], particula);
        }
    }

    /** Pulsos de luz que corren por los circuitos de la cabina. */
    private void pulsos(Canvas c, float dt) {
        if (trazas.length == 0) return;
        for (int k = 0; k < pulsoTraza.length; k++) {
            float[] tr = trazas[pulsoTraza[k]];
            pulsoPos[k] += 70 * d * dt;
            float s = pulsoPos[k], x = tr[0], y = tr[1];
            boolean termino = true;
            for (int i = 2; i < tr.length; i += 2) {
                float dx = tr[i] - tr[i - 2], dy = tr[i + 1] - tr[i - 1], largo = (float) Math.hypot(dx, dy);
                if (s <= largo && largo > 0) { x = tr[i - 2] + dx * s / largo; y = tr[i - 1] + dy * s / largo; termino = false; break; }
                s -= largo;
            }
            if (termino) { pulsoTraza[k] = azar.nextInt(trazas.length); pulsoPos[k] = 0; continue; }
            pulso.setColor(Paleta.conAlfa(p.acento, 0x47));
            c.drawCircle(x, y, 6 * d, pulso);
            pulso.setColor(Paleta.conAlfa(p.brillo, 0xE6));
            c.drawCircle(x, y, 2.2f * d, pulso);
        }
    }
}
