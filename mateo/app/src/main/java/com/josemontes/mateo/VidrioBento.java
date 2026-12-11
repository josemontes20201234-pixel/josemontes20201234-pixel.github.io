package com.josemontes.mateo;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Cajita del estilo «Bento de vidrio», el mismo de las otras apps de Meraki: vidrio oscuro casi transparente,
 * un brillo suave arriba a la izquierda y un borde fino que se ve más claro arriba, como la luz en la orilla del vidrio.
 * «Resaltada» se tiñe del acento; el botón lleno es del acento.
 */
final class VidrioBento extends Drawable {
    static final int TARJETA = 0, FILA = 1, BOTON = 2, BOTON_LLENO = 3, RIEL = 4, BARRA = 5, ESCOGIDO = 6;

    private final Paleta p;
    private final float d, radioDp;
    private final int tipo;
    private final boolean resaltado;
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), brillo = new Paint(Paint.ANTI_ALIAS_FLAG), borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float rad;
    private int alfa = 255;

    VidrioBento(Paleta p, float d, int tipo, boolean resaltado, float radioDp) {
        this.p = p; this.d = d; this.tipo = tipo; this.resaltado = resaltado; this.radioDp = radioDp;
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeWidth(Math.max(1f, d));
    }

    @Override
    protected void onBoundsChange(Rect b) {
        r.set(b);
        float m = borde.getStrokeWidth() / 2f;
        r.inset(m, m);
        if (r.width() <= 0 || r.height() <= 0) return;
        rad = Math.min(radioDp * d, Math.min(r.width(), r.height()) / 2f);
        boolean tenido = resaltado || tipo == ESCOGIDO;
        int[] colores;
        if (tipo == BOTON_LLENO) colores = new int[]{p.brillo, p.acento, p.acento};
        else if (tipo == RIEL || tipo == BARRA) colores = new int[]{Paleta.conAlfa(p.fondo, 0xC2), Paleta.conAlfa(p.fondo, 0xD6), Paleta.conAlfa(p.fondo, 0xE0)};
        else if (tenido) colores = new int[]{Paleta.conAlfa(p.acento, 0x3D), 0x14FFFFFF, 0x0AFFFFFF};
        else colores = new int[]{0x21FFFFFF, 0x0DFFFFFF, 0x07FFFFFF};
        relleno.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, colores, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        // el brillo de arriba a la izquierda (en el botón lleno no hace falta)
        float alcance = Math.max(r.width(), r.height()) * 0.9f;
        brillo.setShader(tipo == BOTON_LLENO ? null : new RadialGradient(r.left, r.top, Math.max(1f, alcance), new int[]{0x17FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        // la orilla: clara arriba y casi invisible abajo
        int arriba = tipo == BOTON_LLENO ? 0x59FFFFFF : tenido ? Paleta.conAlfa(p.brillo, 0xB3) : 0x4DFFFFFF;
        int medio = tipo == BOTON_LLENO ? 0x14FFFFFF : tenido ? Paleta.conAlfa(p.brillo, 0x4D) : 0x24FFFFFF;
        int abajo = tipo == BOTON_LLENO ? 0x00FFFFFF : tenido ? Paleta.conAlfa(p.brillo, 0x33) : 0x17FFFFFF;
        borde.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{arriba, medio, abajo}, new float[]{0f, 0.38f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        if (r.width() <= 0 || r.height() <= 0) return;
        relleno.setAlpha(alfa);
        c.drawRoundRect(r, rad, rad, relleno);
        if (brillo.getShader() != null) { brillo.setAlpha(alfa); c.drawRoundRect(r, rad, rad, brillo); }
        borde.setAlpha(alfa);
        c.drawRoundRect(r, rad, rad, borde);
    }

    /** La forma, para que la sombra (elevación) salga redondeada como la cajita. */
    @Override
    public void getOutline(Outline o) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        o.setRoundRect(b, rad > 0 ? rad : radioDp * d);
        o.setAlpha(tipo == BOTON_LLENO ? 1f : 0.35f);
    }

    @Override public void setAlpha(int a) { alfa = a; invalidateSelf(); }

    @Override public int getAlpha() { return alfa; }

    @Override
    public void setColorFilter(ColorFilter f) {
        relleno.setColorFilter(f);
        brillo.setColorFilter(f);
        borde.setColorFilter(f);
        invalidateSelf();
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
