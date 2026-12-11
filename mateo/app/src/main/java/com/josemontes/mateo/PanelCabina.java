package com.josemontes.mateo;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Panel de la Cabina de nave: metal oscuro con las esquinas cortadas, un filo de luz arriba,
 * una línea de circuito que termina en un punto y una lucecita de estado, como los tableros de JARVIS.
 */
final class PanelCabina extends Drawable {
    static final int TARJETA = 0, FILA = 1, BOTON = 2, BOTON_LLENO = 3, RIEL = 4, BARRA = 5, ESCOGIDO = 6, ETIQUETA = 7;

    private final Paleta p;
    private final float d;
    private final int tipo;
    private final boolean resaltado;
    private final Path forma = new Path(), traza = new Path();
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), bisel = new Paint(Paint.ANTI_ALIAS_FLAG),
            borde = new Paint(Paint.ANTI_ALIAS_FLAG), luz = new Paint(Paint.ANTI_ALIAS_FLAG), aura = new Paint(Paint.ANTI_ALIAS_FLAG),
            circuito = new Paint(Paint.ANTI_ALIAS_FLAG), punto = new Paint(Paint.ANTI_ALIAS_FLAG), barra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float cTL, cTR, cBR, cBL, viaX, viaY;
    private boolean hayTraza;
    private final int alfaBorde;
    private int alfa = 255;

    PanelCabina(Paleta p, float d, int tipo, boolean resaltado) {
        this.p = p; this.d = d; this.tipo = tipo; this.resaltado = resaltado;
        bisel.setStyle(Paint.Style.STROKE);
        bisel.setStrokeWidth(Math.max(1f, d));
        bisel.setColor(0x24FFFFFF);
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeWidth(1.3f * d);
        borde.setStrokeJoin(Paint.Join.MITER);
        borde.setColor(tipo == BOTON_LLENO ? p.brillo : resaltado || tipo == ESCOGIDO ? p.acento : p.medio);
        alfaBorde = tipo == BOTON_LLENO ? 0xFF : resaltado || tipo == ESCOGIDO ? 0xD9 : 0xB3;
        luz.setStyle(Paint.Style.STROKE);
        luz.setStrokeCap(Paint.Cap.ROUND);
        luz.setStrokeWidth(2f * d);
        luz.setColor(p.brillo);
        aura.setStyle(Paint.Style.STROKE);
        aura.setStrokeCap(Paint.Cap.ROUND);
        aura.setStrokeWidth(6f * d);
        aura.setColor(Paleta.conAlfa(p.acento, 0x40));
        circuito.setStyle(Paint.Style.STROKE);
        circuito.setStrokeWidth(Math.max(1f, 1.1f * d));
        circuito.setColor(Paleta.conAlfa(p.medio, 0xA6));
        punto.setColor(p.acento);
        barra.setColor(p.acento);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float m = 1.5f * d;
        r.set(b.left + m, b.top + m, b.right - m, b.bottom - m);
        if (r.width() <= 0 || r.height() <= 0) return;
        float[] c;
        switch (tipo) {
            case TARJETA: c = new float[]{14, 5, 14, 5}; break;
            case RIEL: c = new float[]{18, 6, 18, 6}; break;
            case BARRA: c = new float[]{14, 0, 14, 0}; break;
            case ETIQUETA: c = new float[]{6, 0, 6, 0}; break;
            default: c = new float[]{9, 0, 9, 0}; // filas, botones y el escogido del menú
        }
        float tope = Math.min(r.width(), r.height()) * 0.32f;
        cTL = Math.min(c[0] * d, tope); cTR = Math.min(c[1] * d, tope); cBR = Math.min(c[2] * d, tope); cBL = Math.min(c[3] * d, tope);
        forma.reset();
        forma.moveTo(r.left + cTL, r.top);
        forma.lineTo(r.right - cTR, r.top);
        forma.lineTo(r.right, r.top + cTR);
        forma.lineTo(r.right, r.bottom - cBR);
        forma.lineTo(r.right - cBR, r.bottom);
        forma.lineTo(r.left + cBL, r.bottom);
        forma.lineTo(r.left, r.bottom - cBL);
        forma.lineTo(r.left, r.top + cTL);
        forma.close();
        if (tipo == BOTON_LLENO) relleno.setShader(new LinearGradient(0, r.top, 0, r.bottom, p.brillo, p.acento, Shader.TileMode.CLAMP));
        else if (tipo == ESCOGIDO || tipo == ETIQUETA) relleno.setShader(new LinearGradient(0, r.top, 0, r.bottom, Paleta.conAlfa(p.acento, 0x40), Paleta.conAlfa(p.acento, 0x14), Shader.TileMode.CLAMP));
        else relleno.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                resaltado ? mezcla(p.superficie, p.borde, 0.55f) : Paleta.conAlfa(p.superficie, 0xF2), Paleta.conAlfa(p.fondo2, 0xF5), Shader.TileMode.CLAMP));
        // la línea de circuito, abajo a la derecha (el texto va a la izquierda)
        hayTraza = tipo == TARJETA && r.height() >= 64 * d && r.width() >= 110 * d;
        traza.reset();
        if (hayTraza) {
            float y1 = r.bottom - 9 * d, y2 = y1 - 6 * d, x1 = r.right - cBR - 4 * d, x2 = r.right - r.width() * 0.2f, x3 = x2 - 6 * d;
            viaX = r.right - r.width() * 0.31f;
            viaY = y2;
            traza.moveTo(x1, y1);
            traza.lineTo(x2, y1);
            traza.lineTo(x3, y2);
            traza.lineTo(viaX + 2.5f * d, y2);
        }
    }

    private static int mezcla(int a, int b, float t) {
        int ra = (a >> 16) & 0xFF, ga = (a >> 8) & 0xFF, ba = a & 0xFF, rb = (b >> 16) & 0xFF, gb = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xF2000000 | ((int) (ra + (rb - ra) * t) << 16) | ((int) (ga + (gb - ga) * t) << 8) | (int) (ba + (bb - ba) * t);
    }

    @Override
    public void draw(Canvas c) {
        if (r.width() <= 0 || r.height() <= 0) return;
        relleno.setAlpha(alfa);
        c.drawPath(forma, relleno);
        if (tipo != BOTON_LLENO) {
            bisel.setAlpha(0x24 * alfa / 255);
            c.drawLine(r.left + cTL, r.top + 1.6f * d, r.right - cTR, r.top + 1.6f * d, bisel);
        }
        borde.setAlpha(alfaBorde * alfa / 255);
        c.drawPath(forma, borde);
        if (tipo == TARJETA || tipo == RIEL || tipo == BARRA) {
            // filo de luz sobre el borde de arriba
            float x1 = r.left + cTL + 6 * d, x2 = Math.min(r.right - cTR - 6 * d, x1 + Math.max(24 * d, r.width() * (resaltado ? 0.5f : 0.3f)));
            aura.setAlpha(0x40 * alfa / 255);
            c.drawLine(x1, r.top, x2, r.top, aura);
            luz.setAlpha(0xF2 * alfa / 255);
            c.drawLine(x1, r.top, x2, r.top, luz);
            if (resaltado) {
                float x3 = r.right - cBR - 6 * d, x4 = Math.max(r.left + cBL + 6 * d, x3 - r.width() * 0.22f);
                c.drawLine(x4, r.bottom, x3, r.bottom, aura);
                c.drawLine(x4, r.bottom, x3, r.bottom, luz);
            }
        }
        if (hayTraza) {
            circuito.setAlpha(0xA6 * alfa / 255);
            c.drawPath(traza, circuito);
            c.drawCircle(viaX, viaY, 2.5f * d, circuito);
        }
        if (tipo == TARJETA) { // lucecita de estado arriba a la derecha
            float lx = r.right - cTR - 9 * d, ly = r.top + 9 * d;
            punto.setColor(p.acento);
            punto.setAlpha(0x40 * alfa / 255);
            c.drawCircle(lx, ly, 4.5f * d, punto);
            punto.setColor(p.brillo);
            punto.setAlpha(0xF2 * alfa / 255);
            c.drawCircle(lx, ly, 1.8f * d, punto);
        }
        if (tipo == FILA || tipo == ESCOGIDO) {
            barra.setAlpha(0xE6 * alfa / 255);
            c.drawRect(r.left + d, r.top + cTL, r.left + 3.5f * d, r.bottom - 2 * d, barra);
        }
    }

    @Override public void setAlpha(int a) { alfa = a; invalidateSelf(); }

    @Override public int getAlpha() { return alfa; }

    @Override
    public void setColorFilter(ColorFilter f) {
        for (Paint x : new Paint[]{relleno, bisel, borde, luz, aura, circuito, punto, barra}) x.setColorFilter(f);
        invalidateSelf();
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
