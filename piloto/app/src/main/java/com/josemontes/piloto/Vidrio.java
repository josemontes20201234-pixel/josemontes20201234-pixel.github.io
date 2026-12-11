package com.josemontes.piloto;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Tarjeta de vidrio del estilo «Bento de vidrio»: relleno crema casi transparente, un reflejo de luz arriba a la izquierda
 * y un borde fino que brilla más arriba. «oro» es la tarjeta escogida (teñida de dorado); «brillo» le pone a la grande
 * un resplandor dorado arriba a la derecha.
 */
final class Vidrio extends Drawable {
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG), luz = new Paint(Paint.ANTI_ALIAS_FLAG),
            resplandor = new Paint(Paint.ANTI_ALIAS_FLAG), borde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float radio, grosor;
    private final boolean oro, brillo;

    Vidrio(float densidad, float radioDp, boolean oro, boolean brillo) {
        this.radio = radioDp * densidad;
        this.grosor = Math.max(1f, densidad);
        this.oro = oro;
        this.brillo = brillo;
        borde.setStyle(Paint.Style.STROKE);
        borde.setStrokeWidth(grosor);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        float m = grosor / 2f;
        r.set(b.left + m, b.top + m, b.right - m, b.bottom - m);
        if (r.width() <= 0 || r.height() <= 0) return;
        relleno.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                oro ? new int[]{0x4DE5C574, 0x1AE5C574} : new int[]{0x24FFF6DE, 0x0BFFF6DE}, null, Shader.TileMode.CLAMP));
        luz.setShader(new RadialGradient(r.left, r.top, Math.max(r.width(), r.height()) * 0.9f,
                new int[]{0x1AFFFAEB, 0x00FFFAEB}, null, Shader.TileMode.CLAMP));
        resplandor.setShader(new RadialGradient(r.right, r.top, r.width() * 1.1f,
                new int[]{0x3DD9B55C, 0x00D9B55C}, new float[]{0f, 0.62f}, Shader.TileMode.CLAMP));
        borde.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                oro ? new int[]{0xE6E5C574, 0x80E5C574} : new int[]{0x47FFF2D4, 0x17FFECBE}, null, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        if (r.width() <= 0 || r.height() <= 0) return;
        c.drawRoundRect(r, radio, radio, relleno);
        if (brillo) c.drawRoundRect(r, radio, radio, resplandor);
        c.drawRoundRect(r, radio, radio, luz);
        c.drawRoundRect(r, radio, radio, borde);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter cf) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
