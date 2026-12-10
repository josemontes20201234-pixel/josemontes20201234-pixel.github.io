package com.josemontes.mateo;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * Panel de estilo futurista: esquinas cortadas en diagonal, borde fino y las dos diagonales
 * (arriba a la izquierda y abajo a la derecha) marcadas con el color de acento. «Activo» brilla.
 */
final class Panel extends Drawable {
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), linea = new Paint(Paint.ANTI_ALIAS_FLAG), marca = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path forma = new Path(), marcas = new Path();
    private final float corte, grosor;
    private final boolean brilla;

    /**
     * @param fondo   color de adentro (puede ser transparente)
     * @param borde   color del borde
     * @param acento  color de las esquinas marcadas (0 = sin marcas)
     * @param corte   tamaño de la esquina cortada, en píxeles
     * @param grosor  grosor del borde, en píxeles
     * @param brilla  si el borde brilla (resplandor del color de acento)
     */
    Panel(int fondo, int borde, int acento, float corte, float grosor, boolean brilla) {
        this.corte = corte;
        this.grosor = grosor;
        this.brilla = brilla;
        relleno.setColor(fondo);
        linea.setStyle(Paint.Style.STROKE);
        linea.setStrokeWidth(grosor);
        linea.setColor(borde);
        linea.setStrokeJoin(Paint.Join.MITER);
        marca.setStyle(Paint.Style.STROKE);
        marca.setStrokeWidth(grosor * 2f);
        marca.setStrokeCap(Paint.Cap.ROUND);
        marca.setColor(acento);
        if (brilla && Build.VERSION.SDK_INT >= 28) linea.setShadowLayer(grosor * 6f, 0, 0, acento);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float m = grosor * (brilla ? 4f : 1f), l = b.left + m, t = b.top + m, r = b.right - m, bo = b.bottom - m;
        float c = Math.min(corte, Math.min(r - l, bo - t) / 3f);
        forma.reset();
        forma.moveTo(l + c, t);
        forma.lineTo(r - c, t);
        forma.lineTo(r, t + c);
        forma.lineTo(r, bo - c);
        forma.lineTo(r - c, bo);
        forma.lineTo(l + c, bo);
        forma.lineTo(l, bo - c);
        forma.lineTo(l, t + c);
        forma.close();
        marcas.reset();
        marcas.moveTo(l, t + c);
        marcas.lineTo(l + c, t);
        marcas.moveTo(r, bo - c);
        marcas.lineTo(r - c, bo);
    }

    @Override
    public void draw(Canvas c) {
        c.drawPath(forma, relleno);
        c.drawPath(forma, linea);
        if ((marca.getColor() >>> 24) != 0) c.drawPath(marcas, marca);
    }

    @Override
    public void getOutline(Outline o) {
        if (Build.VERSION.SDK_INT >= 30) o.setPath(forma);
        else o.setRect(getBounds());
    }

    @Override public void setAlpha(int a) { relleno.setAlpha(a); linea.setAlpha(a); marca.setAlpha(a); invalidateSelf(); }

    @Override public void setColorFilter(ColorFilter f) { relleno.setColorFilter(f); linea.setColorFilter(f); marca.setColorFilter(f); invalidateSelf(); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
